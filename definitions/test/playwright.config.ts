import { defineConfig, devices } from '@playwright/test';
import { urls } from './config/config';

const reportDir = process.env.PW_HTML_REPORT_DIR || 'playwright-report';

export default defineConfig({
  testDir: './e2e/',
  /* Run tests in files in parallel */
  fullyParallel: true,
  /* Fail the build on CI if you accidentally left test.only in the source code. */
  forbidOnly: !!process.env.CI,
  /* Retry on CI only */
  retries: 4, // Set the number of retries for all projects
  timeout: 6 * 30 * 1000,
  expect: {
    timeout: 30 * 1000
  },

  /* Opt out of parallel tests on CI. */
  workers: 6,
  // workers: 20,
  reporter: [
    ['list'],
    [
      'html',
      {
        open: 'never',
        outputFolder: reportDir,
        host: '0.0.0.0',
        port: 9223,
        printSteps: true
      }
    ],
    [
      'json',
      {
        outputFile: 'playwright-report/test-results.json'
      }
    ]
  ],
  use: {
    actionTimeout: 30000,
    navigationTimeout: 180000,
    baseURL: urls.xuiUrl,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    launchOptions: {
      // 1
      args: ['--start-maximized']
    }
  },
  // globalSetup: '../src/tests/e2e/global.setup.ts',
  projects: [
    {
      name: 'chromium',
      use: {
        ...devices['Desktop Chrome'],
        viewport: { width: 1500, height: 700 }
      }
    },
    {
      name: 'firefox',
      use: { ...devices['Desktop Firefox'] }
    },
    {
      name: 'webkit',
      use: { ...devices['Desktop Safari'] }
    },
    {
      name: 'MobileChrome',
      use: { ...devices['Pixel 5'] }
    },
    {
      name: 'MobileSafari',
      use: { ...devices['iPhone 12'] }
    },
    {
      name: 'MicrosoftEdge',
      use: { ...devices['Desktop Edge'], channel: 'msedge' }
    }
  ]
});
