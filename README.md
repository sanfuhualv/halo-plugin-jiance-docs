<p align="center">
  <img src="src/main/resources/logo.svg" alt="Jiance Docs 图标" width="88" height="88" />
</p>

<h1 align="center">Jiance Docs · 简册文档</h1>

<p align="center">一个用于 Halo 的文档插件，适合整理软件说明、使用教程和部署指南。</p>

<p align="center">
  <a href="https://blog.sanfuhualv.com/docs">在线体验</a>
  ·
  <a href="https://github.com/sanfuhualv/halo-plugin-jiance-docs">源码仓库</a>
  ·
  <a href="https://github.com/sanfuhualv/halo-plugin-jiance-docs/issues">问题反馈</a>
</p>

## 功能

- 多产品文档空间，支持图标、卡片背景和公开状态设置。
- 多级章节目录，支持排序、折叠和搜索。
- Halo 可视化编辑器与 Markdown 源码编辑、预览。
- 草稿自动保存、发布快照和最近 10 次保存历史。
- 通过 Halo 附件上传图片，自动归入“简册”分类。
- Markdown 导入、正文下载和产品 JSON 备份。
- 独立阅读页面，支持代码高亮、复制、文章目录与手机布局。
- 支持主题覆盖阅读模板；未适配的主题使用插件默认界面。

## 安装与使用

需要 Halo 2.26.0 或以上版本，已在 Halo 2.27.3 验证。

1. 从 GitHub Releases 下载插件 JAR。
2. 在 Halo 后台进入“插件”，使用“本地上传”安装并启用；已有版本使用“升级”。
3. 从“简册文档”进入管理界面，创建产品空间和文档。
4. 编辑后点击发布，访客即可阅读。

- 文档首页：`/docs`
- 管理入口：`/console/docs`

文档分别保存草稿和发布内容。JSON 备份包含未公开内容，请妥善保管；附件文件需要单独备份。

## 本地构建

需要 JDK 21、Node.js 22.18+ 和 npm（推荐 Node.js 24）。首次构建需要联网下载依赖。

```bash
cd ui
npm ci
cd ..
./gradlew build
```

Windows 使用 `gradlew.bat build`。安装包生成于 `build/libs/plugin-jiance-docs-0.3.0.jar`。

前端构建包含类型检查和目录逻辑测试；完整构建还会运行后端测试。

## 主题适配

主题可提供 `templates/jiance-docs.html`，通过 Halo 的模板解析接口覆盖阅读页面。模板需要保留 `#app` 挂载点，并通过 `jianceReaderAssets` 加载插件提供的脚本和样式。

主题自己提供导航和署名时，在根 HTML 元素上设置 `data-jiance-theme="true"`，可隐藏插件默认的顶部导航与内容底部署名；章节侧栏署名仍保留。没有该模板的主题自动使用插件默认页面。

## 项目与许可证

- 源码：https://github.com/sanfuhualv/halo-plugin-jiance-docs
- 问题反馈：https://github.com/sanfuhualv/halo-plugin-jiance-docs/issues
- 作者：sanfuhualv
- 许可证：[GPL-3.0](LICENSE)

第三方依赖及许可证见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。
