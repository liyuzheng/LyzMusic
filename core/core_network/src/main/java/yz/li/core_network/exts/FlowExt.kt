package yz.li.core_network.exts

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import yz.li.core_network.Result

// 修改原因：返回 Job 让调用方可以取消单笔请求，原来的 Unit 返回值无法取消。
inline fun <reified T : Any> Flow<T>.completedIn(
    scope: CoroutineScope,
    crossinline callback: (r: Result<T>) -> Unit
): Job {
    callback(Result.Loading(true))
    return this@completedIn
        .onEach { callback(Result.Success(it)) }
        .onCompletion { cause ->
            when (cause) {
                null -> callback(Result.Completion())
                is CancellationException -> callback(Result.Cancel())
                // 普通异常此时 cause != null，不会误发 Completion，交给下游 catch 处理
            }
            callback(Result.Loading(false))
        }
        .catch { throwable ->
            if (throwable is CancellationException) throw throwable
            callback(Result.Failure(throwable.toPair()))
        }
        .launchIn(scope)
}
