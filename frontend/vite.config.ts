import { fileURLToPath, URL } from 'node:url';
import {
  ConfigEnv, defineConfig, loadEnv, UserConfig
} from 'vite';
import react from '@vitejs/plugin-react';

// https://vitejs.dev/config/
export default defineConfig(async ({ mode }: ConfigEnv) => {
  const { default: istanbul } = await import('vite-plugin-istanbul');
  const scaleMock = loadEnv(mode, process.cwd(), 'VITE_').VITE_SCALE_MOCK === 'true';
  const config: UserConfig = {
    define: {} as any,
    plugins: [
      {
        name: 'build-html',
        apply: 'build',
        transformIndexHtml: (html) => ({
          html,
          tags: [
            {
              tag: 'script',
              attrs: {
                src: '/env.js'
              },
              injectTo: 'head'
            }
          ]
        })
      },
      {
        // Local dev only: with VITE_SCALE_MOCK=true, `npm start` swaps navigator.serial
        // for a simulated balance (src/mocks/scale/). `vite build` never runs this
        // plugin, so the app code and bundle know nothing about the simulator.
        name: 'scale-simulator',
        apply: 'serve',
        transformIndexHtml: (html) => (scaleMock
          ? {
            html,
            tags: [
              {
                tag: 'script',
                attrs: { type: 'module' },
                children: [
                  "import { installSimulatedSerial } from '/src/mocks/scale/simulatedSerial.ts';",
                  'installSimulatedSerial();',
                  "console.info('[scale] Simulated balance active (VITE_SCALE_MOCK). Control it via window.scaleMock.');"
                ].join('\n'),
                injectTo: 'head'
              }
            ]
          }
          : html)
      },
      react(),
      istanbul({
        extension: ['.ts', '.tsx'],
        cypress: true
      })
    ],
    build: {
      outDir: 'build',
      sourcemap: true
    },
    server: {
      port: 3000,
      watch: {
        ignored: ['**/coverage/**', '**/cypress-coverage/**', '**/cypress/**']
      }
    },
    preview: {
      port: 3000
    },
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url))
      }
    }
  };

  if (mode === 'development') {
    if (config.define) {
      config.define.global = {};
    }
  }

  return config;
});
