package yz.li.core_network.exts

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.serialization.SerializationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import yz.li.core_network.BaseRequest
import yz.li.core_network.BaseResponse
import yz.li.core_network.Repo
import yz.li.core_network.StringBaseResponse
import yz.li.core_tools.exts.toObject
import yz.li.core_network.Result

/**
 * desc:
 * createed by liyuzheng on 2023/3/3 15:03
 */

/***********************************build request*****************************************/
/**
 * dsl build repo
 */
inline fun repo(init: BaseRequest.() -> Unit): Repo {
    val repo = Repo()
    val req = BaseRequest()
    req.init()
    repo.req = req
    return repo
}

/***********************************build request*****************************************/


/**
 * repo 返回值build为flow
 */
inline fun <reified T : BaseResponse> Repo.toFlow() = flow {
    val jsonResult = execute()
    //接收String类型返回值，特殊处理
    if (T::class.java == StringBaseResponse::class.java) {
        emit(StringBaseResponse(jsonResult) as T)
    } else {
        // 修改原因：项目统一使用 kotlinx.serialization，不再抛 Gson 的 JsonSyntaxException。
        val rsp: T = jsonResult.toObject<T>()
            ?: throw SerializationException("请求网络执行结果转化为object失败")
        emit(rsp)
    }
}.flowOn(Dispatchers.IO)

/**
 * request one repo
 */
// 修改原因：返回 Job，调用方可取消单笔请求；原来是 Unit，无法取消。
inline fun <reified T : BaseResponse> Repo.request(
    coroutineScope: CoroutineScope, crossinline callback: (r: Result<T>) -> Unit
): Job {
    return coroutineScope.request(this, callback)
}

suspend inline fun <reified T : BaseResponse> Repo.request(): T {
    val jsonResult = execute()
    return if (T::class.java == StringBaseResponse::class.java) {
        StringBaseResponse(jsonResult) as T
    } else {
        // 修改原因：同上，反序列化失败改抛 kotlinx.serialization.SerializationException。
        jsonResult.toObject<T>() ?: throw SerializationException("请求网络执行结果转化为object失败")
    }
}
