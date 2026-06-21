# Story Vocabulary Review

一个本地运行的故事生词复习系统：从台词本和生词表中生成词卡，让孩子先根据画面和原句猜词义，再用间隔复习巩固。

当前项目最初为亲子英语阅读场景制作，但核心功能已经尽量通用化，可以用于其他故事书、分级读物、动画台词、课程文本。

## 功能

- 扫描本地 PDF：自动识别台词本 PDF 和生词表 PDF。
- 生成词卡：单词、前后台词、剧情提问、故事义答案、页面配图。
- 手动录入：没有 PDF 或扫描不准时，可直接在页面录入词卡。
- 读音：使用浏览器自带英文语音播放单词和原句，并支持语速调节。
- 间隔复习：按温和版记忆曲线安排下次复习。
- 错词复盘：点“不会”的卡会在本轮最后再出现一次。
- 本地保存：进度保存在 `server/data/progress.json`。
- 自动生成候选生词表：没有现成生词 PDF 时，可运行 `python3 generate_vocab.py` 从台词本自动提取高频词并生成候选表。

## 新手先看这里（Windows）

不需要账号、Git、命令行基础，也不需要 API Key。材料和复习进度都只保存在这台电脑上。

第一次使用时，只做下面四步：

1. 下载项目的 ZIP 压缩包，右键选择“全部解压缩”。不要直接在压缩包里运行。
2. 安装 [Python 3.10 或更新版本](https://www.python.org/downloads/)。在安装程序的第一个页面勾选 `Add python.exe to PATH`，再点安装。
3. 打开解压后的项目文件夹，双击 `start_review_system.bat`。文件类型应是“Windows 批处理文件”，不是 `app.py`、PDF 或 `server/start_review_system.ps1`。
4. 第一次会出现一个黑色启动窗口并自动安装所需组件，请等待它完成。浏览器随后会自动打开复习系统。

首次安装需要联网；之后日常使用不需要联网。黑色启动窗口在使用期间必须保持打开，关闭它就会停止系统。

浏览器没有自动打开时，在 Microsoft Edge 或 Chrome 地址栏输入：

```text
http://127.0.0.1:8765
```

## 日常启动

以后每次只需要双击 `start_review_system.bat`，其余不用操作。Windows 可能会对从互联网下载的 `.bat` 文件显示安全提醒；只运行来自可信发布地址、且已自行检查过的项目文件。

## macOS / Linux

双击启动脚本面向 Windows。macOS 或 Linux 上，在项目根目录运行：

```bash
python3 -m pip install --user -r requirements.txt
python3 server/app.py --open
```

## 在平板上复习

Android 平板原生客户端已实现，工程在 `clients/android/`，详见 `clients/android/README.md`。

服务端默认只监听 `127.0.0.1`，平板必须能连到这台机器才能使用 Android 客户端。让平板和这台电脑连同一个 Wi-Fi，然后用 `--lan` 启动：

```bash
python3 server/app.py --lan --open
```

启动时控制台会打印出局域网 IP（例如 `http://192.168.1.10:8765`），把这个地址填到 Android 客户端的「设置 → 服务地址」里即可。

`--lan` 会绑定到 `0.0.0.0`，意味着同一 Wi-Fi 下的设备都能访问。本系统没有身份认证，**只在可信家庭网络使用**，不要在公共网络里这样启动。

## 准备材料

把材料放到 `data/pdfs/` 文件夹（与 `start_review_system.bat` 同一个项目根下），不要放进 `server/` 文件夹：

- 台词本 PDF：最好包含类似 `Speaker: sentence` 的英文台词。
- 生词 PDF：支持百词斩导出的 `Classic Vocabulary List / Word Meaning` 类表格。

PDF 必须能选中、复制出文字；纯扫描图片型 PDF 目前不会自动 OCR。遇到这种材料，可以先 OCR，或在系统里用“手动录入”添加词卡。

然后在网页左侧点“扫描材料”。

如果没有生词 PDF，有两种方式：

1. **自动生成候选生词表**：在项目根目录运行 `python3 generate_vocab.py`，它会扫描 `data/pdfs/` 里的台词本，自动提取高频候选词，生成：
   - `data/pdfs/vocab_auto_generated.pdf`：可直接查看或打印的候选表
   - `server/data/candidate_vocab.json`：候选词 JSON，可编辑补充中文释义后再扫描
   
   生成后先在 `candidate_vocab.json` 里补充中文释义，再点“扫描材料”导入。
2. **手动录入**：直接在网页左侧点“手动录入”，输入单词、故事义、剧情提问和原句。

第一次导入后，建议在词库里抽查几张卡：确认故事义、剧情提问和页面配图都对应正确；不准确的卡可以点“改这张卡”。

## 重复单词

导入时会按“单词 + 故事语境”合并：

- 同一个词出现在同一句故事原句里：只保留一张复习卡。
- 同一个词来自多个生词 PDF：不会重复复习，只会记录多个来源。
- 同一个词出现在不同故事或不同句子里：会保留多张卡，因为故事义可能不同。
- 没有匹配到原句的重复词：合并为一张词卡；需要时可手动补充故事义和剧情提问。

## 项目配置

项目专用信息放在：

```text
server/config/project_config.json
```

可配置内容：

- `episode_titles`：把 `Book 1 / p1` 这类编号映射为故事标题。
- `context_overrides`：人工校正“故事里的意思”和“剧情提问”；可用 `context_match` 指定关联台词。
- `word_aliases`：处理生词表拼写和台词拼写不一致，例如 `toasting -> tasting`。

开源或迁移到新材料时，可参考：

```text
server/config/project_config.example.json
```

建议提交 `project_config.example.json`，不要提交自己的 `project_config.json`，因为里面可能包含具体读物、课程或孩子的学习数据。

不创建 `project_config.json` 也可以启动；系统会使用 PDF 文件名作为材料标题。需要更准确的标题、故事义或剧情提问时，再把示例文件复制为 `project_config.json` 后填写。

## 遇到问题怎么办

- 黑色窗口说找不到 Python：重新安装上面链接里的 Python，并在安装时勾选 `Add python.exe to PATH`，然后重启电脑再双击启动文件。
- 黑色窗口说安装失败：确认电脑能上网，关闭窗口后再双击一次；仍失败时，把窗口内容截图保存。
- 浏览器没有打开：手动输入 `http://127.0.0.1:8765`。如果窗口显示的是其他端口，以窗口里的网址为准。
- 没有英文读音：优先用 Microsoft Edge 或 Chrome；仍无声音时检查系统音量和英文语音包。页面右上角可拖动滑块调节语速。
- 词义或配图不对：在页面打开“词库”，点对应词卡后用“改这张卡”修正；图片型 PDF 则需要 OCR 或手动录入。

## 运行测试

项目已包含 pytest 测试，覆盖 HTTP API、静态文件路由和路径安全等基础行为。在仓库根目录运行：

```bash
python3 -m pytest server/tests/
```

测试会启动一个临时 HTTP 服务，并读写真实的 `server/data/` 数据文件（包括 `items.json` 和 `progress.json`）。运行前建议先备份 `server/data/progress.json`，并确保 `server/data/items.json` 已生成（可通过网页“扫描材料”或已有数据）。

## 换电脑与备份

换电脑前，先关闭黑色启动窗口，再备份 `server/data/progress.json`。手动录入过词卡时，也备份 `server/data/manual_items.json`。新电脑按上面的四步启动成功后，把这两个文件放回相同位置即可继续原来的复习进度。

系统只监听本机 `127.0.0.1`，不会把 PDF、词卡或复习记录上传到互联网。

## 不建议提交的内容

`.gitignore` 已默认排除：

- `*.pdf`
- `server/data/`
- `server/config/project_config.json`
- `__pycache__/`
- Android 构建产物（`clients/android/.gradle/`、`build/`、`local.properties` 等）

原因是 PDF 通常有版权，`data/` 是本地生成的图片、词卡和个人复习进度，`project_config.json` 可能包含具体读物或学习数据。

## 文档

- [系统说明](server/README.md)
- [Android 平板客户端说明](clients/android/README.md)
- [Android 平板客户端实现计划](docs/superpowers/plans/2026-06-21-android-pad-client.md)
- [通用性 Review](docs/GENERALITY_REVIEW.md)
