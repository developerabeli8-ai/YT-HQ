package com.example

import com.example.gateway.ModelRouter
import com.example.model.DefaultAgentCatalog
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.TaskComplexity
import com.example.security.CredentialLookup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentSystemUnitTest {

    private class FakeVault(private val configured: Set<ProviderType> = emptySet()) : CredentialLookup {
        override fun hasProviderKey(providerType: ProviderType): Boolean = providerType in configured
    }

    @Test
    fun catalog_contains_all_19_unique_agents() {
        val agents = DefaultAgentCatalog.createDefaultAgents("test_user")
        assertEquals(19, agents.size)
        assertEquals(19, agents.map { it.agentKey }.toSet().size)
        assertTrue(agents.all { it.systemInstruction.isNotBlank() })
        assertTrue(agents.all { it.inputSchemaJson.isNotBlank() && it.outputSchemaJson.isNotBlank() })
        assertTrue(agents.all { it.allowedTools.isNotEmpty() })
    }

    @Test
    fun model_router_falls_back_to_gemini_when_remote_key_missing() {
        val router = ModelRouter()
        val agent = DefaultAgentCatalog.createDefaultAgents("u1")
            .first { it.agentKey == "scriptwriter" }
            .copy(providerType = ProviderType.OPENROUTER.name, modelName = "anthropic/claude-3.7-sonnet")

        val providers = mapOf(
            ProviderType.OPENROUTER to ProviderConfig(
                providerType = ProviderType.OPENROUTER.name,
                defaultModel = "anthropic/claude-3.7-sonnet",
                fallbackModel = "openai/gpt-4o-mini",
                enabled = true
            ),
            ProviderType.GEMINI to ProviderConfig(
                providerType = ProviderType.GEMINI.name,
                defaultModel = "gemini-3.8-flash",
                fallbackModel = "gemini-3.5-flash-lite",
                enabled = true
            )
        )

        val decision = router.selectRoute(
            agent = agent,
            providers = providers,
            complexity = TaskComplexity.STANDARD,
            budgetRemainingUsd = 4.0,
            vault = FakeVault(emptySet())
        )

        assertEquals(ProviderType.GEMINI, decision.primaryProvider)
        assertEquals("gemini-3.8-flash", decision.primaryModel)
    }

    @Test
    fun model_router_uses_openrouter_when_enabled_and_key_present() {
        val router = ModelRouter()
        val agent = DefaultAgentCatalog.createDefaultAgents("u1")
            .first { it.agentKey == "scriptwriter" }
            .copy(providerType = ProviderType.OPENROUTER.name, modelName = "anthropic/claude-3.7-sonnet")

        val providers = mapOf(
            ProviderType.OPENROUTER to ProviderConfig(
                providerType = ProviderType.OPENROUTER.name,
                defaultModel = "anthropic/claude-3.7-sonnet",
                fallbackModel = "openai/gpt-4o-mini",
                enabled = true
            )
        )

        val decision = router.selectRoute(
            agent = agent,
            providers = providers,
            complexity = TaskComplexity.STANDARD,
            budgetRemainingUsd = 4.0,
            vault = FakeVault(setOf(ProviderType.OPENROUTER))
        )

        assertEquals(ProviderType.OPENROUTER, decision.primaryProvider)
        assertEquals("anthropic/claude-3.7-sonnet", decision.primaryModel)
    }

    @Test
    fun model_router_downgrades_to_lite_when_budget_low() {
        val router = ModelRouter()
        val agent = DefaultAgentCatalog.createDefaultAgents("u1")
            .first { it.agentKey == "creative_director" }

        val providers = DefaultAgentCatalog.createDefaultProviders("u1").associateBy { it.providerEnum() }
        val decision = router.selectRoute(
            agent = agent,
            providers = providers,
            complexity = TaskComplexity.STANDARD,
            budgetRemainingUsd = 0.10,
            vault = FakeVault(emptySet())
        )

        assertEquals(ProviderType.GEMINI, decision.primaryProvider)
        assertEquals("gemini-3.5-flash-lite", decision.primaryModel)
    }
}
