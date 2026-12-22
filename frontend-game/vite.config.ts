import {defineConfig} from 'vite';

/**
 * Vite 配置
 *
 * 针对 Phaser 游戏的优化：
 * 1. 禁用代码分割（Phaser 不宜拆包）
 * 2. 静态资源内联阈值调高（小贴图直接内联）
 * 3. 开发服务器代理到后端
 */

export default defineConfig({
  base: './',
  build: {
    // Phaser 为单页游戏，不宜代码分割
    rollupOptions: {
      output: {
        manualChunks: undefined,
      },
    },
    // 静态资源内联阈值（小于 8KB 的贴图直接内联为 base64）
    assetsInlineLimit: 8192,
  },
  server: {
    port: 5173,
    // 代理后端 API（开发时）
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
  optimizeDeps: {
    include: ['phaser', 'zustand', 'axios'],
  },
});
