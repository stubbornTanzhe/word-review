# Word Review Android Client

Kotlin + Jetpack Compose 平板客户端。通过 HTTP 调用根目录 `server/` 提供的 REST API,与浏览器端 `clients/webui/` 共用同一份词卡数据。

## 前置条件

- JDK 17
- Android SDK(通过 Android Studio 安装最简单),`ANDROID_HOME` 指向 SDK 根目录
- 一台 Android 平板(系统 8.0 / API 26 以上)或 Android Emulator

## 首次引导 Gradle Wrapper

仓库里只提交了 `gradle/wrapper/gradle-wrapper.properties`,因为 `gradle-wrapper.jar` 是二进制。第一次构建前需要本地生成 wrapper:

```bash
cd clients/android
# 方式 A:本机装了 gradle
gradle wrapper --gradle-version 8.9

# 方式 B:用 Android Studio 打开 clients/android/,IDE 会自动生成 wrapper
```

生成后会得到 `gradlew`、`gradlew.bat`、`gradle/wrapper/gradle-wrapper.jar`。

## 配置 server 地址

App 默认连接 `http://10.0.2.2:8765`(模拟器内指宿主机)。真机使用时,在设置页改成 server 所在机器的局域网地址,例如 `http://192.168.1.10:8765`。

server 默认只监听 `127.0.0.1`,要让平板访问,需要显式绑定到局域网口(详见根目录 `README.md` 的"局域网使用"章节):

```bash
python3 server/app.py --host 0.0.0.0 --port 8765
```

## 构建 & 运行

```bash
cd clients/android
./gradlew assembleDebug                       # 构建 debug APK
./gradlew installDebug                        # 装到连着的设备
./gradlew test                                # 跑 JVM 单元测试
./gradlew connectedAndroidTest                # 跑 instrumented 测试(需要设备)
```

## 模块结构

```text
app/src/main/java/com/example/wordreview/
├── WordReviewApplication.kt        # @HiltAndroidApp 入口
├── MainActivity.kt                 # 单 Activity,承载 Compose 导航
├── data/                           # Retrofit、DTO、Repository
├── domain/                         # 纯 Kotlin 调度器、模型
├── service/                        # TTS 等平台服务
└── ui/                             # Compose 屏幕、组件、主题
```

## 与 server 的契约

App 调用的接口与浏览器端完全一致,详见根目录 `AGENTS.md` 的 `server/app.py` 章节:

- `GET /api/state` - 全部词卡与统计
- `GET /api/session?limit=N` - 今日到期队列
- `POST /api/review` - 提交评分(`again` / `hard` / `good` / `easy`)
- `POST /api/item` - 编辑词卡
- `GET /data/page_images/<file>.png` - 页面配图(直接用 Coil 加载)
