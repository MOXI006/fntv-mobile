# fntv-mobile（Android）

飞牛 NAS（fnOS）的第三方 Android 影视客户端，通过官方 apk 重画界面，支持弹幕。

## 主要功能

- 弹幕：自建服务对接，支持本地文件。
- 原画直连：直读 NAS 文件，不走转码，拖动秒响应。
- 解码兜底：硬解优先，失败可切软解，再不行一键转码。
- 媒体浏览：继续观看、海报墙、跨库搜索与分季选集。
- 播放体验：倍速、画面比例、音轨/字幕切换、进度互通、画中画。
- 连接：局域网页直连，外网走 FN ID 中转，自带本地回环代理。

## 使用流程

1. 安装 APK，允许「安装未知来源应用」。
2. 首次打开填服务器地址（如 `http://192.168.1.10:5666`）和账号密码；自签证书已放行，https 也能直连。
3. 也可以只填 FN ID 和密码，不在同一局域网时自动走中转登录。
4. 登录后进首页，能看到继续观看、媒体库卡片和各库最新内容。
5. 通过媒体库、分类或搜索定位片源，进详情页选分集。
6. 点播放进原生播放器；控制条可切换音轨、画质、字幕、倍速和画面比例。
7. 要弹幕的话，在「我 → 弹幕」填自建服务地址并打开开关。

## 弹幕

- 数据来源：自建 dandanplay 兼容服务（默认 9321 端口），按「剧名 + 集号」匹配，结果按播放项缓存，同一集下次直接复用。
- 手动匹配：搜番剧、选剧集，点哪集下哪集。
- 本地弹幕文件：支持 `xml`（哔哩哔哩、弹弹play 导出）、`json`、`ass` 三种，载入后不会被自动匹配覆盖。
- 三种类型：滚动、顶部、底部。
- 可调项：显示区域、速度、透明度、字号、描边、同屏上限、密度、行距、帧率、时间偏移、时间轴缩放、加载上限。
  
  推荐用 [danmu_api](https://github.com/huangxd-/danmu_api) 部署弹幕服务


## 项目结构

```
fntv-mobile/
├── app
│   ├── AndroidManifest.xml
│   ├── assets/www             WebView 前端（index.html / app.js / style.css / hls.min.js）
│   ├── res                    清单资源（主题、字符串、启动图标）
│   └── src/com/fntv/mobile
│       ├── MainActivity             WebView 宿主与 JS 桥
│       ├── LocalServer              回环代理：静态资源、接口补头、Range、m3u8 改写
│       ├── Net / Sign / Config      自签证书放行、Authx 签名、配置存取
│       ├── FnApi / FnConnect / FnIdLoginActivity   FN ID 登录
│       ├── PlayerActivity           原生播放器：控制条、手势、轨道、错误处理
│       ├── Codec / Tracks           解码能力探测、音轨与字幕轨
│       ├── DanmuView / DanmuRows / DanmuManager   弹幕渲染、排布规则、数据层
│       ├── Subtitle / SubtitleView  字幕解析与渲染
│       └── Cast                     DLNA 投屏
├── libs/exo                   ExoPlayer 2.18.7 与 FFmpeg 扩展（四个 ABI 的 .so）
├── tools                      自检与调试工具（danmucheck / sigcheck / subcheck、CDP 追踪、像素量测）
└── build.sh                   aapt2 + d8 + zipalign + apksigner 构建脚本
```

## 免责声明

第三方客户端，与飞牛官方无关。接口来自公开的第三方实现，官方调整接口后可能失效。
