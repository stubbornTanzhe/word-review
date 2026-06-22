# AGENTS.md

> 本文件面向 AI 编程助手。假设读者对项目一无所知，以下内容完全基于当前仓库实际文件与代码，不做额外推测。

---

## 项目概述

这是一个**本地运行的故事生词复习系统**（Story Vocabulary Review）。核心目标：从台词本 PDF 和生词表 PDF 中抽取内容，生成“问题 - 提示 - 原句 - 答案”形式的词卡，并使用间隔复习算法安排每日复习。

项目由以下部分组成：

- **后端**：一个纯 Python 实现的本地 HTTP 服务器，使用标准库 `http.server`。
- **前端**：无框架的静态页面（HTML / CSS / JavaScript），使用浏览器自带英文语音合成（Web Speech API）播放单词与原句。
- **PDF 处理**：使用 `pypdf`、`pdfplumber`、`PyMuPDF` 提取文本、表格和页面截图。
- **数据存储**：全部以 JSON 文件保存在 `server/data/`，不上传网络。

项目最初为亲子英语阅读场景制作，但已尽量通用化：换材料时通常只需替换 PDF 与配置文件，无需修改 Python 代码。

---

## 项目结构

```text
.
├── README.md                         # 面向用户的完整使用说明（中文）
├── requirements.txt                  # Python 依赖
├── start_review_system.bat           # Windows 双击启动脚本
├── data/
│   └── pdfs/                         # 用户提供的台词本 / 生词表 PDF（已 gitignore）
├── server/                           # Python HTTP 服务 + PDF 扫描 + 复习调度
│   ├── README.md                     # 系统功能说明
│   ├── start_review_system.ps1       # PowerShell 启动脚本
│   ├── app.py                        # HTTP 服务与复习调度核心
│   ├── importer.py                   # PDF 扫描、词卡生成、配置读取
│   ├── config/
│   │   ├── project_config.json       # 项目专用配置（已 gitignore）
│   │   └── project_config.example.json   # 配置示例，可提交
│   ├── data/                         # 运行时生成的 JSON 与页面截图（已 gitignore）
│   │   ├── items.json                # 当前词库
│   │   ├── progress.json             # 每张卡的复习进度
│   │   ├── manual_items.json         # 手动录入的词卡
│   │   └── page_images/              # 从台词本 PDF 截取的页面图
│   └── tests/                        # pytest 测试
├── clients/
│   ├── webui/                        # 浏览器端单页应用（被 server 静态服务）
│   │   ├── index.html
│   │   ├── app.js
│   │   └── styles.css
│   └── android/                      # Android 平板原生客户端（Kotlin + Compose）
└── docs/                             # 计划、设计、复盘文档
```

**关键说明**：

- 没有 `pyproject.toml`、`setup.py` 等顶层构建配置；Python 部分直接运行源码。
- Android 子工程在 `clients/android/` 自带 Gradle 配置。
- `server/config/project_config.json` 与 `server/data/` 已加入 `.gitignore`，不应提交；提交 `project_config.example.json` 作为模板。
- 服务同时为浏览器端 `clients/webui/` 和 Android 客户端提供 HTTP API；PDF 与页面图通过 `/data/...` 路径服务。

---

## 技术栈

- **语言**：Python 3.10+
- **Web 服务**：`http.server`（`BaseHTTPRequestHandler` + `ThreadingHTTPServer`）
- **PDF 解析**：
  - `pdfplumber`：表格提取、前两页文本判断
  - `pypdf`：台词本整本文本提取
  - `PyMuPDF`（`fitz`）：生成页面截图（可选，缺失时只影响配图）
- **前端**：原生 HTML / CSS / JS
- **语音**：Web Speech API（`speechSynthesis`）
- **数据格式**：UTF-8 JSON

---

## 启动与运行

### 首次安装

```bash
python3 -m pip install --user -r requirements.txt
```

依赖列表（`requirements.txt`）：

```text
pypdf>=4.0
pdfplumber>=0.11.0
PyMuPDF>=1.24.0
```

### 日常启动

Windows：双击 `start_review_system.bat`。

macOS / Linux：

```bash
python3 server/app.py --open
```

### 命令行参数

```text
--host      默认 127.0.0.1
--port      默认 8765（若被占用会自动尝试 8766~8794）
--open      启动后自动打开浏览器
--no-scan   启动时不扫描 PDF（仍然可以之后在网页里点“扫描材料”）
--lan       等价于 --host 0.0.0.0，并打印局域网 IP，方便平板访问
```

### 访问地址

默认：

```text
http://127.0.0.1:8765
```

加 `--lan` 后会列出所有局域网地址（例如 `http://192.168.1.10:8765`），填到 Android 客户端的「设置 → 服务地址」即可。

---

## 代码组织与主要模块

### `server/app.py`

HTTP 服务入口，同时负责复习进度调度：

- `ReviewHandler`：处理 `GET` / `POST` 请求，提供静态文件、JSON API。
- 静态文件根目录 `STATIC_DIR` 指向项目根下的 `clients/webui/`，所以浏览器端 SPA 与 Python 服务分目录存放但由同一个 server 提供。
- API 路由：
  - `GET /api/state`：全部词卡与统计
  - `GET /api/session`：今日到期队列（默认 limit=12）
  - `GET /api/health`：连通性探测，返回 `{ok: true, version, today}`
  - `POST /api/scan`：扫描工作目录 PDF 并重新生成 `items.json`
  - `POST /api/review`：提交复习结果（`again/hard/good/easy`）
  - `POST /api/item`：编辑单张词卡的故事义/剧情提问
  - `POST /api/manual-item`：手动添加词卡
  - `POST /api/reset-progress`：清空复习进度
- 间隔复习：`EBBINGHAUS_INTERVALS = [1, 2, 4, 7, 15, 30, 60, 90]`
  - `again`：本轮最后重复一次；复盘后再错则明天见
  - `hard`：明天见
  - `good`：步进 +1，按曲线安排
  - `easy`：步进 +2
- 静态文件与 `data/` 文件通过前缀路由提供，使用 `path.resolve()` 做基础目录检查。

### `server/importer.py`

PDF 扫描与词卡生成：

- `scan_workspace()`：递归扫描项目根目录下除 `server`、`clients`、`tmp` 外的所有 PDF（默认放在 `data/pdfs/`），分类为 `script` 或 `vocab`，生成 `items.json`。
- `classify_pdf()`：根据文件名、关键词与文本特征判断 PDF 类型。
- `parse_script_contexts()`：解析 `Speaker: sentence` 格式的台词本。
- `parse_vocab_words()`：优先使用 `pdfplumber` 表格提取百词斩式词表；失败则回退正则。
- `find_matching_contexts()` / `choose_primary_context()`：将生词匹配到台词。
- `infer_story_answer()` / `scene_question()`：生成“故事义”与“剧情提问”，支持配置覆盖。
- `render_page_image()`：使用 PyMuPDF 截取对应 PDF 页面。
- `create_manual_item()`：处理手动录入。

### `clients/webui/`

- `index.html`：单页布局，包含复习视图与词库视图。
- `app.js`：
  - 调用上述 API
  - 管理复习队列、错词复盘、词库搜索
  - 使用 `speechSynthesis` 播放英文
- `styles.css`：响应式样式，支持移动端。

### `clients/android/`

- Kotlin + Jetpack Compose 实现的平板原生客户端。
- 通过 HTTP 调用同一个 `server/` 提供的 API；不直接读本地 JSON。
- 详见 `docs/superpowers/plans/2026-06-21-android-pad-client.md`。

---

## 配置文件

项目专用配置：`server/config/project_config.json`（不存在时会回退到示例默认值）。

示例文件：`server/config/project_config.example.json`。

可配置字段：

- `project_name`：项目名称
- `episode_titles`：把 `Book 1 / p1` 等材料编号映射为故事标题，键为数字字符串，如 `"1": "Work and Play"`
- `context_overrides`：以归一化单词为键，覆盖生成的故事义、剧情提问或指定关联台词
  - `answer`：故事里的中文意思
  - `question`：给孩子的推理问题
  - `hint`：简短剧情提示
  - `context_match`：用于选择或关联台词的英文短语
- `word_aliases`：处理生词表拼写与台词拼写不一致，如 `"toasting": ["tasting"]`

**约定**：示例文件可以提交到仓库；`project_config.json` 包含具体读物或孩子学习数据，默认已忽略。

---

## 数据文件

运行时生成，全部位于 `server/data/`，不应提交。

- `items.json`：当前生成的全部词卡，包含 `version`、`generated_at`、`stats`、`items`。
  - 单张词卡字段：`id`、`no`、`word`、`normalized_word`、`question`、`story_answer`、`scene_hint`、`episode`、`speaker`、`page`、`sentence`、`script_pdf`、`image_path`、`source_vocab_pdf`、`source_vocab_pdfs`、`original_fragment`、`original_fragments`、`contexts`、`guide`、`needs_review`、`confidence`、`manual`、`user_edited` 等。
- `progress.json`：每张卡的学习进度，结构为 `{"version": 1, "items": {"<id>": {"box"/"step": ..., "streak": ..., "due": "YYYY-MM-DD", "last_review": ..., "last_rating": ..., "reviews": []}}}`。
- `manual_items.json`：通过“手动录入”添加的词卡。
- `page_images/`：台词本页面截图。

---

## 代码风格约定

- Python 源码顶部的 `from __future__ import annotations` 保留，支持 PEP 563 风格注解。
- 类型注解：函数参数与返回值使用 `type hint`，例如 `-> dict[str, Any]`、`Path | None`。
- 路径操作统一使用 `pathlib.Path`。
- JSON 读写使用 `encoding="utf-8"`、`ensure_ascii=False`、`indent=2`。
- 字符串格式化以 f-string 为主。
- 常量使用全大写下划线命名，如 `EBBINGHAUS_INTERVALS`、`DEFAULT_CONFIG`。
- 代码注释主要使用英文；用户可见字符串主要使用中文。
- 文件保存前使用 `mkdir(parents=True, exist_ok=True)` 确保目录存在。

---

## 测试说明

- 当前仓库**没有测试框架**（无 `pytest`、`unittest` 测试文件）。
- 验证方式以手动运行为主：
  1. 安装依赖。
  2. 启动 `python3 server/app.py --open`。
  3. 在网页中点击“扫描材料”，检查日志与 `/api/state` 返回的统计。
  4. 抽查词库中的卡片，确认 `story_answer`、`scene_hint`、`image_path`、`sentence` 等字段是否正确。
  5. 点“不会/有点会/会了/太简单”后检查 `progress.json` 是否按预期更新。

---

## 部署与发布

- 本项目设计为**本地单机运行**，默认只监听 `127.0.0.1`，不对外暴露。
- 没有 Docker、CI/CD、打包或线上部署流程。
- Windows 用户通过 `start_review_system.bat` 启动；macOS / Linux 用户直接运行 `python3 server/app.py --open`。
- 发布/迁移时：
  - 备份 `server/data/progress.json` 与 `server/data/manual_items.json`。
  - 不要提交 PDF、数据目录、本地配置文件。

---

## 安全与隐私注意事项

- 服务默认绑定 `127.0.0.1`，不监听公网，PDF 与学习数据不会上传。
- 没有身份验证或授权机制，不要在公共网络中修改绑定地址为 `0.0.0.0`。
- 静态文件路由通过 `/static/` 与 `/data/` 前缀服务，使用 `Path.resolve()` 检查越界访问；但仍应避免将敏感文件放入 `server/data/`。
- `.gitignore` 已排除 `*.pdf`、`server/data/`、`server/config/project_config.json` 等，提交前请确认没有误把版权材料或隐私数据加入版本控制。
- 依赖中的 PDF 库会解析用户提供的本地 PDF，请确保 PDF 来源可信。

---

## 给 AI 助手的常用修改入口

| 需求 | 对应文件 |
|---|---|
| 改复习算法/调度/接口 | `server/app.py` |
| 改 PDF 扫描/匹配/词卡生成 | `server/importer.py` |
| 改前端交互/语音/样式 | `clients/webui/app.js`、`styles.css`、`index.html` |
| 增加新材料标题或校准词义 | `server/config/project_config.json`（先复制示例） |
| 改启动命令/脚本 | `start_review_system.bat`、`server/start_review_system.ps1` |

---

## 版本与许可证

- 代码风格与结构来自当前仓库 HEAD。
- 项目根目录包含 `LICENSE` 文件，请按该许可证处理代码。
