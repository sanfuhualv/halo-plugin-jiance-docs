import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";
export default defineConfig(({ command }) => ({
  base: command === "build" ? "/plugins/jiance-docs/assets/" : "/",
  plugins: [vue()],
  build: { outDir: "build/site", assetsDir: "reader", emptyOutDir: true },
  server: { port: 5179, proxy: { "/apis": "http://localhost:8090" } },
}));
