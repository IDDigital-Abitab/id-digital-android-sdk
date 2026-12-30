package uy.com.abitab.iddigitalsdk.data.network

import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.koin.core.component.KoinComponent
import uy.com.abitab.iddigitalsdk.domain.models.IDDigitalSDKEnvironment
import uy.com.abitab.iddigitalsdk.utils.BadResponseError
import uy.com.abitab.iddigitalsdk.utils.ChallengeValidationError
import uy.com.abitab.iddigitalsdk.utils.DeviceNotAssociatedError
import uy.com.abitab.iddigitalsdk.utils.ForbiddenError
import uy.com.abitab.iddigitalsdk.utils.IDDigitalError
import uy.com.abitab.iddigitalsdk.utils.InvalidApiKeyError
import uy.com.abitab.iddigitalsdk.utils.InvalidChallengeIdError
import uy.com.abitab.iddigitalsdk.utils.InvalidDocumentError
import uy.com.abitab.iddigitalsdk.utils.InvalidPinError
import uy.com.abitab.iddigitalsdk.utils.ServiceUnavailableError
import uy.com.abitab.iddigitalsdk.utils.SessionHasUncompletedChallengesError
import uy.com.abitab.iddigitalsdk.utils.TooManyAttemptsError
import uy.com.abitab.iddigitalsdk.utils.TransactionNotFoundError
import uy.com.abitab.iddigitalsdk.utils.UnexpectedResponseError
import uy.com.abitab.iddigitalsdk.utils.ValidationSessionNotFoundError

internal abstract class BaseService : KoinComponent {
    val JSON = "application/json; charset=utf-8".toMediaType()
    val EMPTY_REQUEST_BODY = ByteArray(0).toRequestBody()

    private val baseUrl: String
        get() {
            // Override para desarrollo/testing contra un backend propio, ver
            // IDDigitalClient.initialize(baseUrl). Nunca seteado por STAGING/PRODUCTION.
            val customBaseUrl: String? = getKoin().getProperty("customBaseUrl")
            if (!customBaseUrl.isNullOrBlank()) {
                return customBaseUrl
            }

            val environmentName: String? = getKoin().getProperty("environment")
            val environment = try {
                IDDigitalSDKEnvironment.valueOf(environmentName ?: IDDigitalSDKEnvironment.PRODUCTION.name)
            } catch (e: IllegalArgumentException) {
                IDDigitalSDKEnvironment.PRODUCTION
            }

            return when (environment) {
                IDDigitalSDKEnvironment.STAGING -> "https://auth.identificaciondigital.com.uy/api/v2/sdk"
                IDDigitalSDKEnvironment.PRODUCTION -> "https://auth.identidaddigital.com.uy/api/v2/sdk"
            }
        }

    protected fun buildUrl(path: String): String {
        return "${baseUrl.trimEnd('/')}/$path"
    }

    companion object {
        internal fun extractBackendErrorCode(responseBody: String?): String? {
            if (responseBody.isNullOrBlank()) return null
            return try {
                val json = JsonParser.parseString(responseBody)
                if (!json.isJsonObject) return null
                val codeElement = json.asJsonObject.get("code")
                if (codeElement == null || codeElement.isJsonNull) null
                else codeElement.asString.takeIf { it.isNotBlank() }
            } catch (_: Throwable) {
                null
            }
        }

        internal fun extractBackendErrorMessage(responseBody: String?): String? {
            if (responseBody.isNullOrBlank()) return null
            return try {
                val json = JsonParser.parseString(responseBody)
                if (!json.isJsonObject) return null
                val msgElement = json.asJsonObject.get("message")
                if (msgElement == null || msgElement.isJsonNull) null
                else msgElement.asString.takeIf { it.isNotBlank() }
            } catch (_: Throwable) {
                null
            }
        }

        internal fun mapHttpError(statusCode: Int, responseBody: String?): IDDigitalError {
            val backendCode = extractBackendErrorCode(responseBody)
            val backendMessage = extractBackendErrorMessage(responseBody)

            return when (backendCode) {
                "invalid-sdk-api-key" -> InvalidApiKeyError(backendMessage ?: "Invalid SDK API key")
                "invalid-device-association-token" -> DeviceNotAssociatedError()
                "invalid-identity-document" -> InvalidDocumentError(
                    backendMessage ?: responseBody ?: "Invalid identity document"
                )
                "transaction-not-found" -> TransactionNotFoundError()
                "validation-session-not-found" -> ValidationSessionNotFoundError()
                "session-has-uncompleted-challenges" -> SessionHasUncompletedChallengesError()
                "forbidden" -> ForbiddenError()
                "challenge-not-found", "invalid-challenge" -> InvalidChallengeIdError(
                    backendMessage ?: backendCode
                )
                "too-many-attempts" -> TooManyAttemptsError(backendMessage ?: "Too many attempts")
                "invalid-pin" -> InvalidPinError(backendMessage ?: "Incorrect PIN")
                "liveness-failed" -> ChallengeValidationError(
                    backendMessage ?: "Challenge validation failed"
                )
                "invalid-challenge-type" -> UnexpectedResponseError(statusCode, responseBody)
                else -> when (statusCode) {
                    in 500..599 -> ServiceUnavailableError(statusCode, responseBody)
                    400, 404, 422 -> BadResponseError(statusCode, responseBody)
                    else -> UnexpectedResponseError(statusCode, responseBody)
                }
            }
        }
    }
}
