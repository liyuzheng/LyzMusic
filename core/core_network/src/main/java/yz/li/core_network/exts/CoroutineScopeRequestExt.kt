package yz.li.core_network.exts

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import yz.li.core_network.BaseResponse
import yz.li.core_network.Repo
import yz.li.core_network.Result

// 修改原因：文件名按 CoroutineScope 正确拼写；原 vararg 重载会把泛型推断成抽象类 BaseResponse，
// 运行时无法生成序列化器，故删除；所有请求扩展返回 Job 以支持取消。
inline fun <reified T : BaseResponse> CoroutineScope.request(
    repo: Repo, crossinline callback: (r: Result<T>) -> Unit
): Job {
    return repo.toFlow<T>().completedIn(this, callback)
}

inline fun <reified T1 : BaseResponse, reified T2 : BaseResponse> CoroutineScope.request(
    repo1: Repo,
    repo2: Repo,
    crossinline callback: (r: Result<Pair<T1, T2>>) -> Unit
): Job {
    return combine(repo1.toFlow<T1>(), repo2.toFlow<T2>()) { r1, r2 ->
        Pair(r1, r2)
    }.completedIn(this, callback)
}

inline fun <reified T1 : BaseResponse, reified T2 : BaseResponse, reified T3 : BaseResponse> CoroutineScope.request(
    repo1: Repo,
    repo2: Repo,
    repo3: Repo,
    crossinline callback: (r: Result<Triple<T1, T2, T3>>) -> Unit,
): Job {
    return combine(
        repo1.toFlow<T1>(), repo2.toFlow<T2>(), repo3.toFlow<T3>()
    ) { r1, r2, r3 ->
        Triple(r1, r2, r3)
    }.completedIn(this, callback)
}
