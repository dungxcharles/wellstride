package com.example.wellstride.data

import com.example.wellstride.BuildConfig
import com.example.wellstride.domain.GoalType
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

interface GeminiApiService {
    /**
     * Nhận chuỗi JSON ngắn mô tả buổi chạy (`CoachInput`), tự đóng gói vào payload
     * Gemini REST (`systemInstruction`, `contents`, `generationConfig` + `responseSchema`),
     * gọi API và trả về raw JSON body của Gemini.
     */
    suspend fun generateFeedback(requestJson: String): String
}

private const val BASE_URL = "https://generativelanguage.googleapis.com/"
private const val ENDPOINT = "v1beta/models/gemini-3.5-flash-lite:generateContent"
private const val API_KEY_HEADER = "x-goog-api-key"
private const val TIMEOUT_SECONDS = 15L
private const val JSON_MIME = "application/json"
private const val TEMPERATURE = 0.4

private const val KEY_SYSTEM_INSTRUCTION = "systemInstruction"
private const val KEY_CONTENTS = "contents"
private const val KEY_PARTS = "parts"
private const val KEY_TEXT = "text"
private const val KEY_ROLE = "role"
private const val ROLE_USER = "user"
private const val KEY_GENERATION_CONFIG = "generationConfig"
private const val KEY_RESPONSE_MIME_TYPE = "responseMimeType"
private const val KEY_TEMPERATURE = "temperature"
private const val KEY_RESPONSE_SCHEMA = "responseSchema"
private const val KEY_TYPE = "type"
private const val KEY_DESCRIPTION = "description"
private const val KEY_PROPERTIES = "properties"
private const val KEY_REQUIRED = "required"
private const val KEY_ENUM = "enum"
private const val KEY_MINIMUM = "minimum"
private const val KEY_MAXIMUM = "maximum"

private const val TYPE_OBJECT = "OBJECT"
private const val TYPE_INTEGER = "INTEGER"
private const val TYPE_STRING = "STRING"
private const val TYPE_NUMBER = "NUMBER"

private const val FIELD_SCORE = "score"
private const val FIELD_SUMMARY = "summary"
private const val FIELD_STRENGTH = "strength"
private const val FIELD_IMPROVEMENT = "improvement"
private const val FIELD_RECOVERY_TIP = "recoveryTip"
private const val FIELD_NEXT_GOAL_TYPE = "nextGoalType"
private const val FIELD_NEXT_GOAL_VALUE = "nextGoalValue"

/** `description` chỉ là gợi ý — Planner đã thấy model trả `score = 95` khi thiếu 2 khoá này. */
private const val SCORE_MIN = 1
private const val SCORE_MAX = 10

private const val DESC_SCORE = "Điểm đánh giá buổi chạy, số nguyên từ 1 (rất kém) đến 10 (xuất sắc)"

/**
 * Đơn vị phải nêu rõ theo từng `nextGoalType`, nếu không model trộn km với phút:
 * Planner đã thấy nó trả `6.0` cho mục tiêu `5.0 km` (+20 %, plan yêu cầu +5–10 %).
 */
private const val DESC_NEXT_GOAL_VALUE =
    "Giá trị mục tiêu cho buổi chạy tới, tính theo đúng đơn vị của nextGoalType: " +
        "DISTANCE = km (ví dụ 5.5), TIME = phút (ví dụ 22), PACE = phút/km (ví dụ 6.3). " +
        "Nếu đạt mục tiêu: DISTANCE và TIME thì chỉ TĂNG 5-10% so với mục tiêu vừa hoàn thành, " +
        "còn PACE thì phải GIẢM 5-10% (phút/km nhỏ hơn = nhanh hơn = khó hơn). " +
        "Nếu chưa đạt thì giữ nguyên mục tiêu cũ."

/** Spec §11.1 — giữ nguyên văn, không rút gọn. */
private const val SYSTEM_INSTRUCTION =
    "Bạn là WellStride Coach — huấn luyện viên chạy bộ cá nhân. Nhiệm vụ duy nhất của bạn là " +
        "phân tích dữ liệu buổi chạy, đưa ra lời khuyên phục hồi an toàn và đề xuất mục tiêu " +
        "vừa sức cho buổi chạy kế tiếp. Tuyệt đối từ chối mọi nội dung không liên quan đến " +
        "chạy bộ hoặc thể dục. Trả lời bằng tiếng Việt ngắn gọn, tích cực và tuân thủ nghiêm " +
        "ngặt JSON Schema đã quy định."

/**
 * Nhận `@Body: RequestBody` và trả `ResponseBody` thay vì `String`: nếu để
 * `GsonConverterFactory` serialize một `String`, Retrofit sẽ gửi chuỗi JSON bị escape
 * (`\"...\"`) và Gemini trả 400.
 */
internal interface GeminiRestApi {
    @POST(ENDPOINT)
    suspend fun generateContent(
        @Header(API_KEY_HEADER) apiKey: String,
        @Body body: RequestBody
    ): Response<ResponseBody>
}

class RetrofitGeminiApiService(
    private val apiKey: String = BuildConfig.GEMINI_API_KEY
) : GeminiApiService {

    private val restApi: GeminiRestApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(
                OkHttpClient.Builder()
                    .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .build()
            )
            .build()
            .create(GeminiRestApi::class.java)
    }

    override suspend fun generateFeedback(requestJson: String): String {
        val body = buildRequestJson(requestJson).toRequestBody(JSON_MIME.toMediaType())
        val response = restApi.generateContent(apiKey, body)
        val payload = response.body()
            ?: throw IllegalStateException("Gemini trả về body rỗng (HTTP ${response.code()})")
        return payload.use { it.string() }
    }

    private fun buildRequestJson(requestJson: String): String {
        val systemInstruction = JsonObject().apply {
            add(KEY_PARTS, JsonArray().apply { add(textPart(SYSTEM_INSTRUCTION)) })
        }
        val userContent = JsonObject().apply {
            addProperty(KEY_ROLE, ROLE_USER)
            add(KEY_PARTS, JsonArray().apply { add(textPart(requestJson)) })
        }
        val generationConfig = JsonObject().apply {
            addProperty(KEY_RESPONSE_MIME_TYPE, JSON_MIME)
            addProperty(KEY_TEMPERATURE, TEMPERATURE)
            add(KEY_RESPONSE_SCHEMA, responseSchema())
        }
        return JsonObject().apply {
            add(KEY_SYSTEM_INSTRUCTION, systemInstruction)
            add(KEY_CONTENTS, JsonArray().apply { add(userContent) })
            add(KEY_GENERATION_CONFIG, generationConfig)
        }.toString()
    }

    private fun textPart(text: String): JsonObject = JsonObject().apply {
        addProperty(KEY_TEXT, text)
    }

    /** Spec §11.2 — 7 trường bắt buộc. */
    private fun responseSchema(): JsonObject = JsonObject().apply {
        addProperty(KEY_TYPE, TYPE_OBJECT)
        add(KEY_PROPERTIES, JsonObject().apply {
            add(FIELD_SCORE, field(TYPE_INTEGER, DESC_SCORE).apply {
                addProperty(KEY_MINIMUM, SCORE_MIN)
                addProperty(KEY_MAXIMUM, SCORE_MAX)
            })
            add(FIELD_SUMMARY, field(TYPE_STRING, "Nhận xét tổng quan ngắn gọn trong 1-2 câu"))
            add(FIELD_STRENGTH, field(TYPE_STRING, "1 điểm làm tốt nổi bật"))
            add(FIELD_IMPROVEMENT, field(TYPE_STRING, "1 điểm cần cải thiện ở buổi tới"))
            add(FIELD_RECOVERY_TIP, field(TYPE_STRING, "Gợi ý giãn cơ hoặc bù nước phù hợp lượng calo"))
            add(FIELD_NEXT_GOAL_TYPE, field(TYPE_STRING, null).apply {
                add(KEY_ENUM, JsonArray().apply { goalTypeNames.forEach { add(it) } })
            })
            add(FIELD_NEXT_GOAL_VALUE, field(TYPE_NUMBER, DESC_NEXT_GOAL_VALUE))
        })
        add(KEY_REQUIRED, JsonArray().apply { schemaFields.forEach { add(it) } })
    }

    private fun field(type: String, description: String?): JsonObject = JsonObject().apply {
        addProperty(KEY_TYPE, type)
        if (description != null) addProperty(KEY_DESCRIPTION, description)
    }

    private companion object {
        val goalTypeNames = GoalType.entries.map { it.name }
        val schemaFields = listOf(
            FIELD_SCORE,
            FIELD_SUMMARY,
            FIELD_STRENGTH,
            FIELD_IMPROVEMENT,
            FIELD_RECOVERY_TIP,
            FIELD_NEXT_GOAL_TYPE,
            FIELD_NEXT_GOAL_VALUE
        )
    }
}
