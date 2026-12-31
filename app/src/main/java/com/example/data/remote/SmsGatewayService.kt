package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class Msg91Recipient(
    val mobiles: String,
    val student: String = "",
    val message: String = "",
    val amount: String = "",
    val dueDate: String = "",
    val link: String = ""
)

@JsonClass(generateAdapter = true)
data class Msg91FlowRequest(
    val template_id: String,
    val sender: String,
    val short_url: String = "0",
    val recipients: List<Msg91Recipient>
)

@JsonClass(generateAdapter = true)
data class Fast2SmsRequest(
    val route: String = "dlt",
    val sender_id: String,
    val message: String,
    val variables_values: String,
    val flash: Int = 0,
    val numbers: String
)

interface Msg91Api {
    @POST("api/v5/flow/")
    suspend fun sendFlowSms(
        @Header("authkey") authKey: String,
        @Body request: Msg91FlowRequest
    ): Response<Map<String, Any>>
}

interface Fast2SmsApi {
    @POST("dev/bulkV2")
    suspend fun sendDltSms(
        @Header("authorization") apiKey: String,
        @Body request: Fast2SmsRequest
    ): Response<Map<String, Any>>
}

data class SmsDispatchResult(
    val provider: String,
    val status: String,
    val details: String
)

class SmsGatewayService {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    private val msg91Api: Msg91Api by lazy {
        Retrofit.Builder()
            .baseUrl("https://control.msg91.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(Msg91Api::class.java)
    }

    private val fast2SmsApi: Fast2SmsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://www.fast2sms.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(Fast2SmsApi::class.java)
    }

    fun isConfigured(): Boolean {
        val provider = BuildConfig.SMS_PROVIDER.uppercase()
        return if (provider == "FAST2SMS") {
            isRealSecret(BuildConfig.FAST2SMS_API_KEY) && isRealSecret(BuildConfig.FAST2SMS_DLT_TEMPLATE_ID)
        } else {
            isRealSecret(BuildConfig.MSG91_AUTH_KEY) && isRealSecret(BuildConfig.MSG91_TEMPLATE_ID)
        }
    }

    suspend fun sendSms(
        mobile: String,
        message: String,
        studentName: String = "",
        amount: String = "",
        dueDate: String = "",
        link: String = ""
    ): SmsDispatchResult {
        val clean10 = normalizeIndianMobile(mobile)
        val provider = BuildConfig.SMS_PROVIDER.ifBlank { "MSG91" }.uppercase()

        if (clean10.length != 10) {
            return SmsDispatchResult(
                provider = provider,
                status = "FAILED_INVALID_MOBILE",
                details = "Mobile number must be 10 digits: $mobile"
            )
        }

        if (!isConfigured()) {
            return SmsDispatchResult(
                provider = provider,
                status = "QUEUED_CONFIG_REQUIRED",
                details = "Configure ${provider} API key & DLT Template ID in AI Studio Secrets (.env) to send live carrier SMS."
            )
        }

        return try {
            if (provider == "FAST2SMS") {
                val response = fast2SmsApi.sendDltSms(
                    apiKey = BuildConfig.FAST2SMS_API_KEY,
                    request = Fast2SmsRequest(
                        sender_id = BuildConfig.MSG91_SENDER_ID.ifBlank { "SCHLMT" },
                        message = BuildConfig.FAST2SMS_DLT_TEMPLATE_ID,
                        variables_values = listOf(studentName, amount, dueDate, link)
                            .filter { it.isNotBlank() }
                            .joinToString("|")
                            .ifBlank { message },
                        numbers = clean10
                    )
                )
                if (response.isSuccessful) {
                    SmsDispatchResult(provider, "SENT", "HTTP ${response.code()} via Fast2SMS")
                } else {
                    SmsDispatchResult(provider, "FAILED_HTTP_${response.code()}", response.errorBody()?.string().orEmpty())
                }
            } else {
                val response = msg91Api.sendFlowSms(
                    authKey = BuildConfig.MSG91_AUTH_KEY,
                    request = Msg91FlowRequest(
                        template_id = BuildConfig.MSG91_TEMPLATE_ID,
                        sender = BuildConfig.MSG91_SENDER_ID.ifBlank { "SCHLMT" },
                        recipients = listOf(
                            Msg91Recipient(
                                mobiles = "91$clean10",
                                student = studentName,
                                message = message,
                                amount = amount,
                                dueDate = dueDate,
                                link = link
                            )
                        )
                    )
                )
                if (response.isSuccessful) {
                    SmsDispatchResult(provider, "SENT", "HTTP ${response.code()} via MSG91")
                } else {
                    SmsDispatchResult(provider, "FAILED_HTTP_${response.code()}", response.errorBody()?.string().orEmpty())
                }
            }
        } catch (e: Exception) {
            Log.e("SmsGatewayService", "SMS dispatch error", e)
            SmsDispatchResult(provider, "FAILED_NETWORK", e.localizedMessage ?: "Network error")
        }
    }

    companion object {
        fun normalizeIndianMobile(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return when {
                digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
                digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
                else -> digits
            }
        }

        private fun isRealSecret(value: String): Boolean {
            return value.isNotBlank() && !value.startsWith("YOUR_") && !value.startsWith("MY_")
        }
    }
}
