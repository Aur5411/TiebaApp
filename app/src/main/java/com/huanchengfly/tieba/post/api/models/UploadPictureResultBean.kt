package com.huanchengfly.tieba.post.api.models

import com.google.gson.annotations.SerializedName
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UploadPictureResultBean(
    @SerialName("error_code")
    @SerializedName("error_code")
    val errorCode: String = "",
    @SerialName("error_msg")
    @SerializedName("error_msg")
    val errorMsg: String = "",
    @SerialName("resourceId")
    @SerializedName(value = "resourceId", alternate = ["resource_id"])
    val resourceId: String? = null,
    @SerialName("chunkNo")
    @SerializedName(value = "chunkNo", alternate = ["chunk_no"])
    val chunkNo: String = "",
    @SerialName("picId")
    @SerializedName(value = "picId", alternate = ["pic_id"])
    val picId: String? = null,
    @SerialName("picInfo")
    @SerializedName(value = "picInfo", alternate = ["pic_info"])
    val picInfo: PicInfo? = null
)

@Serializable
data class PicInfo(
    @SerialName("originPic")
    @SerializedName(value = "originPic", alternate = ["origin_pic"])
    val originPic: PicInfoItem? = null,
    @SerialName("bigPic")
    @SerializedName(value = "bigPic", alternate = ["big_pic"])
    val bigPic: PicInfoItem? = null,
    @SerialName("smallPic")
    @SerializedName(value = "smallPic", alternate = ["small_pic"])
    val smallPic: PicInfoItem? = null,
)

@Serializable
data class PicInfoItem(
    @SerializedName("width")
    val width: String = "0",
    @SerializedName("height")
    val height: String = "0",
    @SerializedName("type")
    val type: String = "",
    @SerialName("picUrl")
    @SerializedName(value = "picUrl", alternate = ["pic_url"])
    val picUrl: String = ""
)
