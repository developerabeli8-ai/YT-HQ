package com.example.gateway

import android.util.Log
import com.example.model.AgentProfile
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.TaskComplexity
import com.example.security.CredentialLookup
import com.example.security.EncryptedCredentialVault
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiGatewayRequest(
    val agent: AgentProfile,
    val prompt: String,
    val complexity: TaskComplexity = TaskComplexity.STANDARD,
    val requiresStructuredJson: Boolean = true,
    val budgetRemainingUsd: Double = 5.0
)

data class AiGatewayResponse(
    val text: String,
    val providerUsed: ProviderType,
    val modelUsed: String,
    val promptTokens: Long,
    val completionTokens: Long,
    val totalTokens: Long,
    val estimatedCostUsd: Double,
    val latencyMs: Long,
    val usedFallback: Boolean
)

data class RoutingDecision(
    val primaryProvider: ProviderType,
    val primaryModel: String,
    val fallbackProvider: ProviderType,
    val fallbackModel: String,
    val routingReason: String
)

class ModelRouter {
    fun selectRoute(
        agent: AgentProfile,
        providers: Map<ProviderType, ProviderConfig>,
        complexity: TaskComplexity,
        budgetRemainingUsd: Double,
        vault: CredentialLookup
    ): RoutingDecision {
        val preferredProvider = agent.providerEnum()
        val providerConfig = providers[preferredProvider]
        val hasRemoteKey = when (preferredProvider) {
            ProviderType.GEMINI -> true // Firebase AI Logic requires no client key
            ProviderType.OPENROUTER -> vault.hasProviderKey(ProviderType.OPENROUTER)
            ProviderType.OMNIROUTE -> vault.hasProviderKey(ProviderType.OMNIROUTE)
        }

        val effectiveProvider = if (providerConfig?.enabled == true && hasRemoteKey) {
            preferredProvider
        } else {
            ProviderType.GEMINI
        }

        val primaryModel = when {
            effectiveProvider != preferredProvider -> {
                when (complexity) {
                    TaskComplexity.ROUTINE -> "gemini-3.5-flash-lite"
                    TaskComplexity.STANDARD -> "gemini-3.8-flash"
                    TaskComplexity.CRITICAL_DECISION -> if (budgetRemainingUsd > 1.0) "gemini-3.8-flash" else "gemini-3.5-flash-lite"
                }
            }
            effectiveProvider == ProviderType.GEMINI -> {
                // Cost-aware routing for Gemini models
                when {
                    budgetRemainingUsd < 0.25 -> "gemini-3.5-flash-lite"
                    complexity == TaskComplexity.ROUTINE && agent.modelName == "gemini-3.8-flash" -> "gemini-3.5-flash-lite"
                    else -> agent.modelName.ifBlank { providerConfig?.defaultModel ?: "gemini-3.8-flash" }
                }
            }
            else -> agent.modelName.ifBlank { providerConfig?.defaultModel ?: "google/gemini-2.5-flash" }
        }

        val fallbackModel = agent.fallbackModelName.ifBlank {
            providers[ProviderType.GEMINI]?.fallbackModel ?: "gemini-3.5-flash-lite"
        }

        val fallbackProvider = if (effectiveProvider == ProviderType.GEMINI) {
            ProviderType.GEMINI
        } else {
            ProviderType.GEMINI
        }

        val reason = buildString {
            append("Selected ${effectiveProvider.name}/$primaryModel for ${complexity.name.lowercase()} task")
            if (effectiveProvider != preferredProvider) {
                append(" (routed from ${preferredProvider.name} because provider disabled or key unset)")
            }
        }

        return RoutingDecision(
            primaryProvider = effectiveProvider,
            primaryModel = primaryModel,
            fallbackProvider = fallbackProvider,
            fallbackModel = if (fallbackProvider == ProviderType.GEMINI && !fallbackModel.startsWith("gemini-")) {
                "gemini-3.5-flash-lite"
            } else {
                fallbackModel
            },
            routingReason = reason
        )
    }
}

class AiProviderGateway(
    private val vault: EncryptedCredentialVault,
    private val router: ModelRouter = ModelRouter()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun buildHttpClient(timeoutSeconds: Long): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(timeoutSeconds.coerceIn(10L, 180L), TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds.coerceIn(10L, 180L), TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds.coerceIn(10L, 180L), TimeUnit.SECONDS)
            .build()

    suspend fun execute(
        request: AiGatewayRequest,
        providers: Map<ProviderType, ProviderConfig>
    ): AiGatewayResponse {
        val decision = router.selectRoute(
            agent = request.agent,
            providers = providers,
            complexity = request.complexity,
            budgetRemainingUsd = request.budgetRemainingUsd,
            vault = vault
        )

        val retryLimit = request.agent.retryLimit.toInt().coerceIn(0, 5)
        var lastError: Exception? = null

        for (attempt in 0..retryLimit) {
            try {
                return invokeSingle(
                    provider = decision.primaryProvider,
                    modelName = decision.primaryModel,
                    request = request,
                    providerConfig = providers[decision.primaryProvider],
                    usedFallback = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Attempt ${attempt + 1} failed for ${decision.primaryProvider}/${decision.primaryModel}: ${e.message}")
                if (attempt < retryLimit) {
                    delay(400L * (attempt + 1))
                }
            }
        }

        // Configurable fallback routing when primary provider/model fails
        val shouldTryFallback = decision.fallbackModel.isNotBlank() &&
            (decision.fallbackProvider != decision.primaryProvider || decision.fallbackModel != decision.primaryModel)

        if (shouldTryFallback) {
            try {
                Log.i(TAG, "Routing to fallback ${decision.fallbackProvider}/${decision.fallbackModel}")
                return invokeSingle(
                    provider = decision.fallbackProvider,
                    modelName = decision.fallbackModel,
                    request = request,
                    providerConfig = providers[decision.fallbackProvider],
                    usedFallback = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (fallbackEx: Exception) {
                throw IllegalStateException(
                    "Primary (${decision.primaryModel}) and fallback (${decision.fallbackModel}) failed: ${fallbackEx.message}",
                    fallbackEx
                )
            }
        }

        throw lastError ?: IllegalStateException("AI gateway call failed.")
    }

    suspend fun testConnection(providerConfig: ProviderConfig): Result<String> = try {
        val provider = providerConfig.providerEnum()
        val testAgent = AgentProfile(
            agentKey = "gateway_probe",
            displayName = "Gateway Probe",
            systemInstruction = "Respond with a single short sentence confirming connectivity.",
            providerType = provider.name,
            modelName = providerConfig.defaultModel,
            fallbackModelName = providerConfig.fallbackModel,
            temperature = 0.2,
            maxOutputTokens = 256L,
            timeoutSeconds = providerConfig.timeoutSeconds,
            retryLimit = 0L
        )
        val response = invokeSingle(
            provider = provider,
            modelName = providerConfig.defaultModel,
            request = AiGatewayRequest(
                agent = testAgent,
                prompt = "Ping: confirm model readiness and return {\"status\":\"ok\"}.",
                requiresStructuredJson = false
            ),
            providerConfig = providerConfig,
            usedFallback = false
        )
        Result.success("${response.providerUsed.label} (${response.modelUsed}) OK in ${response.latencyMs}ms")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun invokeSingle(
        provider: ProviderType,
        modelName: String,
        request: AiGatewayRequest,
        providerConfig: ProviderConfig?,
        usedFallback: Boolean
    ): AiGatewayResponse {
        val startMs = System.currentTimeMillis()
        val timeoutMs = request.agent.timeoutSeconds.coerceIn(10L, 180L) * 1000L

        return when (provider) {
            ProviderType.GEMINI -> {
                val customGeminiKey = vault.getApiKey(vault.slotForProvider(ProviderType.GEMINI))
                if (!customGeminiKey.isNullOrBlank()) {
                    invokeDirectGeminiRest(
                        apiKey = customGeminiKey,
                        endpointOverride = providerConfig?.endpointUrl,
                        modelName = modelName,
                        request = request,
                        timeoutMs = timeoutMs,
                        startMs = startMs,
                        usedFallback = usedFallback
                    )
                } else {
                    invokeFirebaseAiLogic(
                        modelName = modelName,
                        request = request,
                        timeoutMs = timeoutMs,
                        startMs = startMs,
                        usedFallback = usedFallback
                    )
                }
            }
            ProviderType.OPENROUTER -> {
                val apiKey = vault.getApiKey(vault.slotForProvider(ProviderType.OPENROUTER))
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("OpenRouter API key is not configured in Gateway Vault.")
                val endpoint = providerConfig?.endpointUrl
                    ?.takeIf { it.startsWith("http") }
                    ?: "https://openrouter.ai/api/v1/chat/completions"
                invokeOpenAiCompatibleGateway(
                    provider = ProviderType.OPENROUTER,
                    endpoint = endpoint,
                    apiKey = apiKey,
                    modelName = modelName,
                    request = request,
                    extraHeaders = mapOf(
                        "HTTP-Referer" to "https://ytagentstudio.app",
                        "X-Title" to "YT Agent Studio"
                    ),
                    timeoutMs = timeoutMs,
                    startMs = startMs,
                    usedFallback = usedFallback
                )
            }
            ProviderType.OMNIROUTE -> {
                val apiKey = vault.getApiKey(vault.slotForProvider(ProviderType.OMNIROUTE))
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("OmniRoute API key is not configured in Gateway Vault.")
                val endpoint = providerConfig?.endpointUrl
                    ?.takeIf { it.startsWith("http") }
                    ?: "https://api.omniroute.dev/v1/chat/completions"
                invokeOpenAiCompatibleGateway(
                    provider = ProviderType.OMNIROUTE,
                    endpoint = endpoint,
                    apiKey = apiKey,
                    modelName = modelName,
                    request = request,
                    extraHeaders = emptyMap(),
                    timeoutMs = timeoutMs,
                    startMs = startMs,
                    usedFallback = usedFallback
                )
            }
        }
    }

    private suspend fun invokeFirebaseAiLogic(
        modelName: String,
        request: AiGatewayRequest,
        timeoutMs: Long,
        startMs: Long,
        usedFallback: Boolean
    ): AiGatewayResponse {
        val safeModel = if (modelName.startsWith("gemini-")) modelName else "gemini-3.8-flash"
        val config = generationConfig {
            temperature = request.agent.temperature.toFloat().coerceIn(0f, 2f)
            maxOutputTokens = request.agent.maxOutputTokens.toInt().coerceIn(128, 16384)
            if (request.requiresStructuredJson) {
                responseMimeType = "application/json"
            }
        }
        val model = Firebase.ai.generativeModel(
            modelName = safeModel,
            generationConfig = config,
            systemInstruction = content { text(request.agent.systemInstruction) }
        )

        val response = withTimeout(timeoutMs) {
            model.generateContent(request.prompt)
        }
        val text = response.text?.trim()
            ?: throw IllegalStateException("Firebase AI Logic returned empty text.")
        val usage = response.usageMetadata
        val promptTokens = usage?.promptTokenCount?.toLong() ?: estimateTokens(request.prompt)
        val completionTokens = usage?.candidatesTokenCount?.toLong() ?: estimateTokens(text)
        val totalTokens = usage?.totalTokenCount?.toLong() ?: (promptTokens + completionTokens)
        val cost = estimateCost(ProviderType.GEMINI, safeModel, promptTokens, completionTokens)

        return AiGatewayResponse(
            text = text,
            providerUsed = ProviderType.GEMINI,
            modelUsed = safeModel,
            promptTokens = promptTokens,
            completionTokens = completionTokens,
            totalTokens = totalTokens,
            estimatedCostUsd = cost,
            latencyMs = System.currentTimeMillis() - startMs,
            usedFallback = usedFallback
        )
    }

    private suspend fun invokeDirectGeminiRest(
        apiKey: String,
        endpointOverride: String?,
        modelName: String,
        request: AiGatewayRequest,
        timeoutMs: Long,
        startMs: Long,
        usedFallback: Boolean
    ): AiGatewayResponse = withContext(Dispatchers.IO) {
        val base = endpointOverride?.takeIf { it.startsWith("http") }?.trimEnd('/')
            ?: "https://generativelanguage.googleapis.com/v1beta"
        val url = "$base/models/$modelName:generateContent?key=$apiKey"
        val bodyJson = JSONObject().apply {
            put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", request.agent.systemInstruction))))
            put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", request.prompt)))))
            put("generationConfig", JSONObject().apply {
                put("temperature", request.agent.temperature)
                put("maxOutputTokens", request.agent.maxOutputTokens)
                if (request.requiresStructuredJson) {
                    put("responseMimeType", "application/json")
                }
            })
        }

        val httpRequest = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        val client = buildHttpClient(timeoutMs / 1000L)
        val rawBody = withTimeout(timeoutMs) {
            client.newCall(httpRequest).execute().use { resp ->
                val txt = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Gemini REST HTTP ${resp.code}: ${txt.take(240)}")
                }
                txt
            }
        }

        val root = JSONObject(rawBody)
        val text = root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
            .orEmpty()
        if (text.isBlank()) throw IllegalStateException("Gemini REST returned empty candidate.")

        val usage = root.optJSONObject("usageMetadata")
        val promptTokens = usage?.optLong("promptTokenCount") ?: estimateTokens(request.prompt)
        val completionTokens = usage?.optLong("candidatesTokenCount") ?: estimateTokens(text)
        val totalTokens = usage?.optLong("totalTokenCount") ?: (promptTokens + completionTokens)

        AiGatewayResponse(
            text = text,
            providerUsed = ProviderType.GEMINI,
            modelUsed = modelName,
            promptTokens = promptTokens,
            completionTokens = completionTokens,
            totalTokens = totalTokens,
            estimatedCostUsd = estimateCost(ProviderType.GEMINI, modelName, promptTokens, completionTokens),
            latencyMs = System.currentTimeMillis() - startMs,
            usedFallback = usedFallback
        )
    }

    private suspend fun invokeOpenAiCompatibleGateway(
        provider: ProviderType,
        endpoint: String,
        apiKey: String,
        modelName: String,
        request: AiGatewayRequest,
        extraHeaders: Map<String, String>,
        timeoutMs: Long,
        startMs: Long,
        usedFallback: Boolean
    ): AiGatewayResponse = withContext(Dispatchers.IO) {
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", request.agent.systemInstruction))
            put(JSONObject().put("role", "user").put("content", request.prompt))
        }
        val bodyJson = JSONObject().apply {
            put("model", modelName)
            put("messages", messages)
            put("temperature", request.agent.temperature)
            put("max_tokens", request.agent.maxOutputTokens)
            if (request.requiresStructuredJson) {
                put("response_format", JSONObject().put("type", "json_object"))
            }
        }

        val reqBuilder = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
        extraHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }

        val client = buildHttpClient(timeoutMs / 1000L)
        val rawBody = withTimeout(timeoutMs) {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val txt = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("${provider.label} HTTP ${resp.code}: ${txt.take(240)}")
                }
                txt
            }
        }

        val root = JSONObject(rawBody)
        val text = root.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()
        if (text.isBlank()) throw IllegalStateException("${provider.label} returned empty response.")

        val usage = root.optJSONObject("usage")
        val promptTokens = usage?.optLong("prompt_tokens") ?: estimateTokens(request.prompt)
        val completionTokens = usage?.optLong("completion_tokens") ?: estimateTokens(text)
        val totalTokens = usage?.optLong("total_tokens") ?: (promptTokens + completionTokens)
        val reportedCost = usage?.optDouble("total_cost", -1.0)?.takeIf { it >= 0.0 }

        AiGatewayResponse(
            text = text,
            providerUsed = provider,
            modelUsed = root.optString("model").ifBlank { modelName },
            promptTokens = promptTokens,
            completionTokens = completionTokens,
            totalTokens = totalTokens,
            estimatedCostUsd = reportedCost ?: estimateCost(provider, modelName, promptTokens, completionTokens),
            latencyMs = System.currentTimeMillis() - startMs,
            usedFallback = usedFallback
        )
    }

    private fun estimateTokens(text: String): Long = (text.length / 4L).coerceAtLeast(1L)

    private fun estimateCost(
        provider: ProviderType,
        modelName: String,
        promptTokens: Long,
        completionTokens: Long
    ): Double {
        val (inPerMillion, outPerMillion) = when {
            modelName.contains("flash-lite", ignoreCase = true) -> 0.075 to 0.30
            modelName.contains("argon", ignoreCase = true) || modelName.contains("pro", ignoreCase = true) -> 1.25 to 5.0
            provider == ProviderType.GEMINI -> 0.15 to 0.60
            else -> 0.25 to 1.00
        }
        return (promptTokens / 1_000_000.0) * inPerMillion + (completionTokens / 1_000_000.0) * outPerMillion
    }

    companion object {
        private const val TAG = "AiProviderGateway"
    }
}
