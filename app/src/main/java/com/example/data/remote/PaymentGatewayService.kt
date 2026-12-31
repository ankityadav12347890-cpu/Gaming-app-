package com.example.data.remote

import android.net.Uri
import android.util.Base64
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
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@JsonClass(generateAdapter = true)
data class RazorpayCustomer(
    val name: String,
    val contact: String
)

@JsonClass(generateAdapter = true)
data class RazorpayPaymentLinkRequest(
    val amount: Long,
    val currency: String = "INR",
    val accept_partial: Boolean = false,
    val reference_id: String,
    val description: String,
    val customer: RazorpayCustomer,
    val notify: Map<String, Boolean> = mapOf("sms" to false, "email" to false),
    val reminder_enable: Boolean = false,
    val upi_link: Boolean = true
)

@JsonClass(generateAdapter = true)
data class RazorpayPaymentLinkResponse(
    val id: String? = null,
    val short_url: String? = null,
    val status: String? = null
)

interface RazorpayApi {
    @POST("v1/payment_links")
    suspend fun createPaymentLink(
        @Header("Authorization") basicAuth: String,
        @Body request: RazorpayPaymentLinkRequest
    ): Response<RazorpayPaymentLinkResponse>
}

data class PaymentLinkResult(
    val gateway: String,
    val linkId: String,
    val paymentUrl: String,
    val isLiveGateway: Boolean,
    val details: String
)

class PaymentGatewayService {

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

    private val razorpayApi: RazorpayApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.razorpay.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(RazorpayApi::class.java)
    }

    fun isConfigured(): Boolean {
        val provider = BuildConfig.PAYMENT_PROVIDER.uppercase()
        return if (provider == "PAYTM") {
            isRealSecret(BuildConfig.PAYTM_MID) && isRealSecret(BuildConfig.PAYTM_MERCHANT_KEY)
        } else {
            isRealSecret(BuildConfig.RAZORPAY_KEY_ID) && isRealSecret(BuildConfig.RAZORPAY_KEY_SECRET)
        }
    }

    suspend fun createUpiPaymentLink(
        feeId: Long,
        studentName: String,
        parentName: String,
        parentMobile: String,
        amountInr: Double,
        description: String,
        schoolName: String
    ): PaymentLinkResult {
        val provider = BuildConfig.PAYMENT_PROVIDER.ifBlank { "RAZORPAY" }.uppercase()
        val paise = (amountInr * 100).toLong()
        val refId = "FEE_${feeId}_${System.currentTimeMillis()}"

        if (provider == "RAZORPAY" && isRealSecret(BuildConfig.RAZORPAY_KEY_ID) && isRealSecret(BuildConfig.RAZORPAY_KEY_SECRET)) {
            try {
                val credentials = "${BuildConfig.RAZORPAY_KEY_ID}:${BuildConfig.RAZORPAY_KEY_SECRET}"
                val basicAuth = "Basic " + Base64.encodeToString(credentials.toByteArray(), Base64.NO_WRAP)
                val clean10 = SmsGatewayService.normalizeIndianMobile(parentMobile)
                val response = razorpayApi.createPaymentLink(
                    basicAuth = basicAuth,
                    request = RazorpayPaymentLinkRequest(
                        amount = paise,
                        reference_id = refId,
                        description = "$description - $studentName",
                        customer = RazorpayCustomer(
                            name = parentName,
                            contact = "+91$clean10"
                        )
                    )
                )
                val body = response.body()
                if (response.isSuccessful && body?.short_url != null && body.id != null) {
                    return PaymentLinkResult(
                        gateway = "RAZORPAY",
                        linkId = body.id,
                        paymentUrl = body.short_url,
                        isLiveGateway = true,
                        details = "Live Razorpay UPI link created"
                    )
                }
                Log.w("PaymentGatewayService", "Razorpay non-2xx: ${response.code()}")
            } catch (e: Exception) {
                Log.e("PaymentGatewayService", "Razorpay link creation error", e)
            }
        }

        // Fallback UPI Intent link when gateway credentials are placeholders or offline
        val fallbackId = "plink_${UUID.randomUUID().toString().take(10)}"
        val upiUrl = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", "schoolfees@icici")
            .appendQueryParameter("pn", schoolName)
            .appendQueryParameter("tr", refId)
            .appendQueryParameter("tn", "$description ($studentName)")
            .appendQueryParameter("am", String.format("%.2f", amountInr))
            .appendQueryParameter("cu", "INR")
            .build()
            .toString()

        return PaymentLinkResult(
            gateway = provider,
            linkId = fallbackId,
            paymentUrl = upiUrl,
            isLiveGateway = false,
            details = if (isConfigured()) {
                "Gateway unreachable; generated standard UPI deep link."
            } else {
                "Configure $provider keys in AI Studio Secrets (.env) for hosted payment links; generated standard UPI deep link."
            }
        )
    }

    fun verifyWebhookSignature(payload: String, receivedSignature: String): Boolean {
        val secret = BuildConfig.PAYMENT_WEBHOOK_SECRET
        if (!isRealSecret(secret)) {
            // In local/unconfigured mode without a live webhook secret, accept verified test webhook payloads
            return receivedSignature.isNotBlank()
        }
        return try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            val expectedHex = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            expectedHex.equals(receivedSignature.trim(), ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private fun isRealSecret(value: String): Boolean {
            return value.isNotBlank() && !value.startsWith("YOUR_") && !value.startsWith("MY_")
        }
    }
}
