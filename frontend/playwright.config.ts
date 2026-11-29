import { mkdtempSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { defineConfig, devices } from '@playwright/test'

/**
 * End-to-end tests against the real application: the packaged jar (backend + built frontend)
 * started on a fresh, empty data directory. Build it first with `mvn -f ../backend/pom.xml package`.
 *
 *   PLAYWRIGHT_CHROME=/usr/bin/google-chrome   use an installed Chrome instead of `npx playwright install`
 *   E2E_PORT=18080                              port for the test server
 *   E2E_BASE_URL=http://host:port               test a server you started yourself (no jar is started)
 */
const port = Number(process.env.E2E_PORT ?? 18080)
const external = process.env.E2E_BASE_URL
// the config is loaded by every worker: create the data directory once and pass it on via the environment
process.env.E2E_DATA_DIR ??= mkdtempSync(join(tmpdir(), 'arsenal-e2e-'))
export const SETUP_KEY = 'E2E-SETUP-KEY-0001'
process.env.E2E_SETUP_KEY = SETUP_KEY

const chrome = process.env.PLAYWRIGHT_CHROME ? { launchOptions: { executablePath: process.env.PLAYWRIGHT_CHROME } } : {}

export default defineConfig({
  testDir: './e2e',
  // the specs share one server and database; they are written to be independent of each other's data
  fullyParallel: false,
  workers: 1,
  retries: process.env.CI ? 1 : 0,
  forbidOnly: !!process.env.CI,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: external ?? `http://127.0.0.1:${port}`,
    locale: 'nl-BE',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    ...chrome,
  },
  projects: [
    { name: 'setup', testMatch: /setup\.spec\.ts/ },
    { name: 'chromium', use: { ...devices['Desktop Chrome'], ...chrome }, dependencies: ['setup'], testIgnore: [/setup\.spec\.ts/, /mobile\.spec\.ts/] },
    { name: 'mobile', use: { ...devices['Pixel 7'], ...chrome }, dependencies: ['setup'], testMatch: /mobile\.spec\.ts/ },
  ],
  webServer: external ? undefined : {
    command: 'java -jar ../backend/target/arsenal.jar',
    url: `http://127.0.0.1:${port}/actuator/health`,
    timeout: 120_000,
    reuseExistingServer: false,
    stdout: 'ignore',
    stderr: 'pipe',
    env: {
      ARSENAL_PORT: String(port),
      ARSENAL_DATA_DIR: process.env.E2E_DATA_DIR,
      ARSENAL_SETUP_KEY: SETUP_KEY,
      ARSENAL_PUBLIC_URL: `http://127.0.0.1:${port}`,
    },
  },
})
