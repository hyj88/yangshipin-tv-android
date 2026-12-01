package com.yangshipin.tv

enum class ChannelCategory(val label: String) {
    CCTV("CCTV"),
    WEISHI("卫视")
}

data class TvChannel(
    val name: String,
    val category: ChannelCategory,
    val subtitle: String = ""
) {
    val displayTitle: String
        get() = if (subtitle.isNotBlank()) "$name $subtitle" else name
}

object DefaultChannels {
    val DEFAULT_CHANNEL = TvChannel("CCTV1", ChannelCategory.CCTV, "综合")

    val cctvList: List<TvChannel> = listOf(
        DEFAULT_CHANNEL,
        TvChannel("CCTV2", ChannelCategory.CCTV, "财经"),
        TvChannel("CCTV3", ChannelCategory.CCTV, "综艺"),
        TvChannel("CCTV4", ChannelCategory.CCTV, "中文国际"),
        TvChannel("CCTV5", ChannelCategory.CCTV, "体育"),
        TvChannel("CCTV5+", ChannelCategory.CCTV, "体育赛事"),
        TvChannel("CCTV6", ChannelCategory.CCTV, "电影"),
        TvChannel("CCTV7", ChannelCategory.CCTV, "国防军事"),
        TvChannel("CCTV8", ChannelCategory.CCTV, "电视剧"),
        TvChannel("CCTV9", ChannelCategory.CCTV, "纪录"),
        TvChannel("CCTV10", ChannelCategory.CCTV, "科教"),
        TvChannel("CCTV11", ChannelCategory.CCTV, "戏曲"),
        TvChannel("CCTV12", ChannelCategory.CCTV, "社会与法"),
        TvChannel("CCTV13", ChannelCategory.CCTV, "新闻"),
        TvChannel("CCTV14", ChannelCategory.CCTV, "少儿"),
        TvChannel("CCTV15", ChannelCategory.CCTV, "音乐"),
        TvChannel("CCTV16", ChannelCategory.CCTV, "奥林匹克"),
        TvChannel("CCTV17", ChannelCategory.CCTV, "农业农村"),
        TvChannel("CCTV4K", ChannelCategory.CCTV, "超高清")
    )

    val weishiList: List<TvChannel> = listOf(
        TvChannel("北京卫视", ChannelCategory.WEISHI),
        TvChannel("东方卫视", ChannelCategory.WEISHI),
        TvChannel("江苏卫视", ChannelCategory.WEISHI),
        TvChannel("浙江卫视", ChannelCategory.WEISHI),
        TvChannel("湖南卫视", ChannelCategory.WEISHI),
        TvChannel("广东卫视", ChannelCategory.WEISHI),
        TvChannel("深圳卫视", ChannelCategory.WEISHI),
        TvChannel("安徽卫视", ChannelCategory.WEISHI),
        TvChannel("山东卫视", ChannelCategory.WEISHI),
        TvChannel("天津卫视", ChannelCategory.WEISHI),
        TvChannel("辽宁卫视", ChannelCategory.WEISHI),
        TvChannel("湖北卫视", ChannelCategory.WEISHI),
        TvChannel("黑龙江卫视", ChannelCategory.WEISHI),
        TvChannel("四川卫视", ChannelCategory.WEISHI),
        TvChannel("重庆卫视", ChannelCategory.WEISHI),
        TvChannel("江西卫视", ChannelCategory.WEISHI),
        TvChannel("东南卫视", ChannelCategory.WEISHI),
        TvChannel("河南卫视", ChannelCategory.WEISHI),
        TvChannel("河北卫视", ChannelCategory.WEISHI),
        TvChannel("贵州卫视", ChannelCategory.WEISHI)
    )
}
