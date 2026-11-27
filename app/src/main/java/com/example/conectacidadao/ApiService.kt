package com.example.conectacidadao

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

// DTOs para IA (Padrão OpenAI/Ollama)
data class GroqMessage(val role: String, val content: String)
data class GroqResponseFormat(val type: String)
data class GroqRequest(
    val model: String,
    val messages: List<GroqMessage>,
    @SerializedName("response_format") val responseFormat: GroqResponseFormat? = null,
    val stream: Boolean = false,
    @SerializedName("max_tokens") val maxTokens: Int? = null,
    val temperature: Double? = null
)

data class GroqChoice(val message: GroqMessage)
data class GroqResponse(val choices: List<GroqChoice>)

// Internal app DTO
data class AiIntentResponse(val response: String, val intent: String?)

interface ApiService {
    @POST("chat/completions")
    suspend fun getGroqResponse(
        @Header("Authorization") auth: String?,
        @Body request: GroqRequest
    ): GroqResponse

    companion object {
        // Provedores de IA suportados
        enum class AiProvider { VPS, GROQ, OPENAI }

        // Provedor ativo. A VPS Ollama antiga saiu do ar; usamos Groq (tier gratuito).
        val ACTIVE_PROVIDER = AiProvider.GROQ

        // Compatibilidade com código existente.
        val USE_VPS: Boolean get() = ACTIVE_PROVIDER == AiProvider.VPS

        // Indica se o provedor ativo aceita response_format json_object com segurança.
        // GROQ (gpt-oss) e VPS podem retornar 400 ao forçar json_object; apenas OpenAI é confiável.
        // O parsing do chat tem fallback (inferIntent), então não depende de json_object.
        fun supportsJsonResponseFormat(): Boolean = ACTIVE_PROVIDER == AiProvider.OPENAI

        // Base URLs
        private const val GROQ_BASE_URL = "https://api.groq.com/openai/v1/"
        private const val VPS_BASE_URL = "http://147.15.106.235:11434/v1/"
        private const val OPENAI_BASE_URL = "https://api.openai.com/v1/"

        // Model Constants
        private const val MODEL_GROQ_LARGE = "llama-3.3-70b-versatile"
        private const val MODEL_GROQ_SMALL = "llama-3.1-8b-instant"
        // Modelo Groq validado pelo usuário via curl (tier gratuito).
        private const val MODEL_GROQ_OSS = "openai/gpt-oss-120b"
        private const val MODEL_VPS_QWEN = "qwen2.5:3b-instruct-q4_K_M"
        private const val MODEL_OPENAI = "gpt-4o-mini"

        fun getActiveModel(preferLarge: Boolean = false): String {
            return when (ACTIVE_PROVIDER) {
                AiProvider.OPENAI -> MODEL_OPENAI
                AiProvider.VPS -> MODEL_VPS_QWEN
                // Groq usa sempre gpt-oss-120b (chat e StepGuide), independente de preferLarge.
                AiProvider.GROQ -> MODEL_GROQ_OSS
            }
        }

        private fun baseUrl(): String {
            return when (ACTIVE_PROVIDER) {
                AiProvider.OPENAI -> OPENAI_BASE_URL
                AiProvider.VPS -> VPS_BASE_URL
                AiProvider.GROQ -> GROQ_BASE_URL
            }
        }

        private val instance: ApiService by lazy {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }

            val client = OkHttpClient.Builder()
                .addInterceptor(logging)
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build()

            Retrofit.Builder()
                .baseUrl(baseUrl())
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService::class.java)
        }

        fun create(): ApiService = instance

        fun getAuthHeader(): String? {
            // VPS Ollama não requer Auth; Groq e OpenAI requerem API Key (lida de local.properties via BuildConfig).
            return when (ACTIVE_PROVIDER) {
                AiProvider.OPENAI -> "Bearer ${BuildConfig.OPENAI_API_KEY}"
                AiProvider.GROQ -> "Bearer ${BuildConfig.GROQ_API_KEY}"
                AiProvider.VPS -> null
            }
        }
    }
}
