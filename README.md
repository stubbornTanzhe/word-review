# Story Vocabulary Review

一个本地运行的故事生词复习系统：从台词本和生词表中生成词卡，让孩子先根据画面和原句猜词义，再用间隔复习巩固。

当前项目最初为亲子英语阅读场景制作，但核心功能已经尽量通用化，可以用于其他故事书、分级读物、动画台词、课程文本。

## 功能

- 扫描本地 PDF：自动识别台词本 PDF 和生词表 PDF。
- 生成词卡：单词、故事原句、剧情提示、故事义答案、页面配图。
- 手动录入：没有 PDF 或扫描不准时，可直接在页面录入词卡。
- 读音：使用浏览器自带英文语音播放单词和原句。
- 间隔复习：按温和版记忆曲线安排下次复习。
- 错词复盘：点“不会”的卡会在本轮最后再出现一次。
- 本地保存：进度保存在 `review_system/data/progress.json`。

## 快速启动

Windows 下双击：

```bat
start_review_system.bat
```

启动后打开：

```text
http://127.0.0.1:8765
```

使用期间请保留启动窗口。关闭窗口即停止服务。

## 准备材料

把材料放到项目根目录：

- 台词本 PDF：最好包含类似 `Speaker: sentence` 的英文台词。
- 生词 PDF：支持百词斩导出的 `Classic Vocabulary List / Word Meaning` 类表格。

然后在网页左侧点“扫描材料”。

如果没有生词 PDF，也可以点“手动录入”，直接输入单词、故事义、提示和原句。

## 项目配置

项目专用信息放在：

```text
review_system/config/project_config.json
```

可配置内容：

- `episode_titles`：把 `Book 1 / p1` 这类编号映射为故事标题。
- `context_overrides`：人工校正“故事里的意思”和“剧情提示”。
- `word_aliases`：处理生词表拼写和台词拼写不一致，例如 `toasting -> tasting`。

开源或迁移到新材料时，可参考：

```text
review_system/config/project_config.example.json
```

建议提交 `project_config.example.json`，不要提交自己的 `project_config.json`，因为里面可能包含具体读物、课程或孩子的学习数据。

## 不建议提交的内容

`.gitignore` 已默认排除：

- `*.pdf`
- `review_system/data/`
- `__pycache__/`

原因是 PDF 通常有版权，`data/` 是本地生成的图片、词卡和个人复习进度。

## 文档

- [系统说明](review_system/README.md)
- [通用性 Review](docs/GENERALITY_REVIEW.md)
