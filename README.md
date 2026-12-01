# 央视频 TV（Android TV）

将 [央视频直播页](https://www.yangshipin.cn/tv/home) 封装为适配遥控器操作的 Android TV 应用，启动默认全屏播放 **中央一（CCTV1）**。

## 核心功能

- **默认中央一全屏无闪现启动**：伪装桌面 Chrome 请求头、清除 `X-Requested-With` 并拦截 `m.yangshipin.cn` 移动端跳转；启动期间覆盖全屏纯黑遮罩，隐藏原网页顶部栏和默认灰色占位图，待视频首帧出画后平滑淡入。
- **左侧隐藏选台菜单**：将原网页右侧的「CCTV / 卫视」选台栏移至 App 左侧并默认隐藏。
  - 菜单隐藏时：按遥控器 **确定键** 或 **上 / 下方向键** 呼出菜单；按两下 **返回键** 退出应用。
  - 菜单显示时：**上 / 下** 选台，**左 / 右** 切换 `CCTV` / `卫视` 分类，**返回**（或在 CCTV 栏按左）隐藏菜单。
- **30 秒自动换台 + 按确定立即换台**：
  - 上下选中其他频道后若不按确定键，右上角开始 30 秒倒计时，倒计时结束自动在页内无刷新切换；期间继续上下选台会重置倒计时。
  - 按遥控器 **确定键** 立即取消倒计时并马上切台。
  - 按 **返回键** 或将焦点移回当前正在播放的频道可取消待切换倒计时。
- **15 分钟定时弹窗**：打开 App 15 分钟后自动弹出赞赏码图片，按遥控器 **返回键** 关闭该弹窗并继续观看。

## 编译与安装

```bash
# 编译正式版 yangshipinTV.apk（需在 app/ 目录下放置签名密钥 yangshipin-release.jks）
gradle assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease

# 输出路径：app/build/outputs/apk/release/yangshipinTV.apk
adb install -r app/build/outputs/apk/release/yangshipinTV.apk
```
