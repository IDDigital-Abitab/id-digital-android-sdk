package uy.com.abitab.iddigitalsdk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uy.com.abitab.iddigitalsdk.data.network.BaseService
import uy.com.abitab.iddigitalsdk.utils.BadResponseError
import uy.com.abitab.iddigitalsdk.utils.CameraPermissionError
import uy.com.abitab.iddigitalsdk.utils.ChallengeValidationError
import uy.com.abitab.iddigitalsdk.utils.DeviceNotAssociatedError
import uy.com.abitab.iddigitalsdk.utils.ForbiddenError
import uy.com.abitab.iddigitalsdk.utils.InvalidApiKeyError
import uy.com.abitab.iddigitalsdk.utils.InvalidChallengeIdError
import uy.com.abitab.iddigitalsdk.utils.InvalidDocumentError
import uy.com.abitab.iddigitalsdk.utils.InvalidPinError
import uy.com.abitab.iddigitalsdk.utils.NoInternetConnection
import uy.com.abitab.iddigitalsdk.utils.ServiceUnavailableError
import uy.com.abitab.iddigitalsdk.utils.SessionHasUncompletedChallengesError
import uy.com.abitab.iddigitalsdk.utils.TooManyAttemptsError
import uy.com.abitab.iddigitalsdk.utils.TransactionNotFoundError
import uy.com.abitab.iddigitalsdk.utils.UnexpectedResponseError
import uy.com.abitab.iddigitalsdk.utils.UserCancelledError
import uy.com.abitab.iddigitalsdk.utils.ValidationSessionNotFoundError
import uy.com.abitab.iddigitalsdk.utils.isTerminalChallengeError

class SDKErrorAndPinContractTest {

    @Test
    fun extractBackendErrorCode_parsesValidJsonAndHandlesMalformedInput() {
        assertEquals(
            "invalid-pin",
            BaseService.extractBackendErrorCode("""{"code":"invalid-pin","message":"Bad PIN"}""")
        )
        assertNull(BaseService.extractBackendErrorCode(null))
        assertNull(BaseService.extractBackendErrorCode(""))
        assertNull(BaseService.extractBackendErrorCode("not-json"))
        assertNull(BaseService.extractBackendErrorCode("""{"message":"no code"}"""))
    }

    @Test
    fun mapHttpError_mapsAllMvpBackendErrorCodes() {
        assertTrue(
            BaseService.mapHttpError(403, """{"code":"invalid-sdk-api-key","message":"Bad key"}""")
                is InvalidApiKeyError
        )
        assertTrue(
            BaseService.mapHttpError(401, """{"code":"invalid-device-association-token"}""")
                is DeviceNotAssociatedError
        )
        assertTrue(
            BaseService.mapHttpError(422, """{"code":"invalid-identity-document","message":"Invalid"}""")
                is InvalidDocumentError
        )
        assertTrue(
            BaseService.mapHttpError(404, """{"code":"transaction-not-found"}""")
                is TransactionNotFoundError
        )
        assertTrue(
            BaseService.mapHttpError(404, """{"code":"validation-session-not-found"}""")
                is ValidationSessionNotFoundError
        )
        assertTrue(
            BaseService.mapHttpError(400, """{"code":"session-has-uncompleted-challenges"}""")
                is SessionHasUncompletedChallengesError
        )
        assertTrue(
            BaseService.mapHttpError(403, """{"code":"forbidden"}""")
                is ForbiddenError
        )
        assertTrue(
            BaseService.mapHttpError(404, """{"code":"challenge-not-found"}""")
                is InvalidChallengeIdError
        )
        assertTrue(
            BaseService.mapHttpError(422, """{"code":"invalid-challenge"}""")
                is InvalidChallengeIdError
        )
        assertTrue(
            BaseService.mapHttpError(422, """{"code":"too-many-attempts"}""")
                is TooManyAttemptsError
        )
        assertTrue(
            BaseService.mapHttpError(401, """{"code":"invalid-pin"}""")
                is InvalidPinError
        )
        assertTrue(
            BaseService.mapHttpError(422, """{"code":"liveness-failed"}""")
                is ChallengeValidationError
        )
        assertTrue(
            BaseService.mapHttpError(422, """{"code":"invalid-challenge-type"}""")
                is UnexpectedResponseError
        )
    }

    @Test
    fun mapHttpError_fallsBackByHttpStatusCodeWhenBackendCodeIsAbsent() {
        assertTrue(BaseService.mapHttpError(503, "{}") is ServiceUnavailableError)
        assertTrue(BaseService.mapHttpError(400, "{}") is BadResponseError)
        assertTrue(BaseService.mapHttpError(404, "{}") is BadResponseError)
        assertTrue(BaseService.mapHttpError(422, "{}") is BadResponseError)
        assertTrue(BaseService.mapHttpError(418, "{}") is UnexpectedResponseError)
    }

    @Test
    fun isTerminalChallengeError_distinguishesTerminalErrorsFromRecoverableValidation() {
        assertTrue(TooManyAttemptsError("lockout").isTerminalChallengeError())
        assertTrue(NoInternetConnection().isTerminalChallengeError())
        assertTrue(InvalidApiKeyError("bad").isTerminalChallengeError())
        assertTrue(DeviceNotAssociatedError().isTerminalChallengeError())
        assertTrue(ServiceUnavailableError(502, null).isTerminalChallengeError())
        assertTrue(CameraPermissionError("denied").isTerminalChallengeError())
        assertTrue(UserCancelledError("cancelled").isTerminalChallengeError())

        assertFalse(ChallengeValidationError().isTerminalChallengeError())
        assertFalse(InvalidPinError("wrong").isTerminalChallengeError())
        assertFalse(BadResponseError(422, null).isTerminalChallengeError())
    }
}
