package com.example.chemicslab.data.remote

import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Typed data-layer errors mapped from network/storage exceptions.
 */
sealed class DataError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class NoConnection(cause: Throwable? = null) : DataError("Немає з'єднання з мережею", cause)
    class Timeout(cause: Throwable? = null) : DataError("Сервер не відповідає", cause)
    class Server(val code: Int, cause: Throwable? = null) : DataError("Помилка сервера ($code)", cause)
    class Unauthorized(cause: Throwable? = null) : DataError("Немає доступу до даних", cause)
    class Unknown(cause: Throwable? = null) : DataError("Невідома помилка", cause)
}

fun Throwable.toDataError(): DataError = when (this) {
    is DataError -> this
    is SocketTimeoutException -> DataError.Timeout(this) // перевіряється раніше за IOException
    is IOException -> DataError.NoConnection(this)
    else -> DataError.Unknown(this)
}

suspend fun <T> safeCall(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e // скасування не є помилкою даних
    } catch (e: Throwable) {
        Result.failure(e.toDataError())
    }
