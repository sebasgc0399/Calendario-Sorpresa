import { defineConfig } from 'vitest/config'

// Kept apart from vite.config.ts so the PWA plugin does not run under tests.
// The rules tests need the Firestore emulator: run them with `npm test`.
export default defineConfig({
  test: {
    environment: 'node',
    include: ['tests/**/*.test.ts'],
  },
})
