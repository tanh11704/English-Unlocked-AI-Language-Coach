package com.englishunlocked.learner.presentation.dto

import com.englishunlocked.learner.domain.Personality
import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size

private const val MIN_DAILY_MINUTES = 5L
private const val MAX_DAILY_MINUTES = 240L

@Schema(name = "LearnerProfile")
data class LearnerProfile(
    @field:Size(min = 1)
    @field:ArraySchema(minItems = 1, uniqueItems = true, schema = Schema(minLength = 1))
    @param:JsonProperty("goals")
    val goals: Set<
        @Size(min = 1)
        String,
    >,
    @field:Min(MIN_DAILY_MINUTES)
    @field:Max(MAX_DAILY_MINUTES)
    @param:JsonProperty("dailyMinutes")
    val dailyMinutes: Int,
    @field:Size(min = 1)
    @param:JsonProperty("sourceLanguage")
    val sourceLanguage: String,
    @field:Size(min = 1)
    @param:JsonProperty("targetLanguage")
    val targetLanguage: String,
    @field:Size(min = 1)
    @field:Schema(
        description = "Giọng tham chiếu của ngôn ngữ đích, độc lập với ngôn ngữ giao diện.",
        example = "en-US",
    )
    @param:JsonProperty("locale")
    val locale: String,
    @param:JsonProperty("profession")
    val profession: String? = null,
    @field:ArraySchema(schema = Schema(minLength = 1))
    @param:JsonProperty("techStack")
    val techStack: List<
        @Size(min = 1)
        String,
    >? = null,
    @field:Schema(
        implementation = Personality::class,
        description = "Mặc định FRIENDLY_MENTOR. Bỏ qua để giữ lựa chọn cũ.",
    )
    @param:JsonProperty("personalityId")
    val personalityId: String? = null,
    @field:Schema(minimum = "0", maximum = "3", description = "Mức đùa mong muốn, mặc định 1. Bỏ qua để giữ mức cũ.")
    @param:JsonProperty("roastLevel")
    val roastLevel: Int? = null,
)

@Schema(name = "ReviewSettings")
data class ReviewSettings(
    // Không dùng @DecimalMin/@DecimalMax trên Kotlin Double vì Bean Validation ném UnexpectedTypeException.
    // Miền giá trị [0.80, 0.97] bước 0.01 được kiểm tra tại DesiredRetention.ofRatio(...).
    @field:Schema(
        minimum = "0.80",
        maximum = "0.97",
        multipleOf = 0.01,
        example = "0.90",
        description = "Xác suất mong muốn nhớ được thẻ khi đến hạn, 0.90 tương ứng 90%.",
    )
    @param:JsonProperty("desiredRetention")
    val desiredRetention: Double,
)

@Schema(description = "Chọn ít nhất ba mã khác nhau hoặc nhập một chủ đề riêng.")
data class LearnerInterests(
    @field:ArraySchema(uniqueItems = true, schema = Schema(description = "tech, travel, football, food, music"))
    @param:JsonProperty("tags")
    val tags: Set<String>,
    @param:JsonProperty("customText")
    val customText: String? = null,
)
