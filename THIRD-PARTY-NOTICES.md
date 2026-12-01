# Third-party notices

The reader bundles Vue (MIT). Both browser interfaces bundle Marked (MIT), DOMPurify (Apache-2.0 OR MPL-2.0), and highlight.js (BSD-3-Clause). Their license texts are packaged in `META-INF/licenses/` in the plugin JAR.

The Console interface uses Halo's shared Vue and UI runtime. Halo and its developer tools retain their own licenses. These runtime libraries are supplied by Halo, rather than repackaged as Java dependencies in this plugin.

- Vue: https://github.com/vuejs/core
- Marked: https://github.com/markedjs/marked
- DOMPurify: https://github.com/cure53/DOMPurify
- highlight.js: https://github.com/highlightjs/highlight.js
- Halo: https://github.com/halo-dev/halo

The Console editor uses `@halo-dev/richtext-editor` 2.26.0 (GPL-3.0), supplied by Halo as a shared module. It is not bundled into the plugin UI. Its upstream project is https://github.com/halo-dev/halo/tree/main/ui/packages/editor .

Jiance Docs 0.3.0 is distributed under GPL-3.0. Third-party components retain their own license terms. Copyright (c) 2026 sanfuhualv.
