import { defineConfig } from 'cypress';
import { loadEnv } from 'vite';
import codeCoverageTask from '@cypress/code-coverage/task';
import cypressSplit from 'cypress-split';
import { addCucumberPreprocessorPlugin } from '@badeball/cypress-cucumber-preprocessor';
import { createEsbuildPlugin } from '@badeball/cypress-cucumber-preprocessor/esbuild';
import createBundler from '@bahmutov/cypress-esbuild-preprocessor';
import { ONE_MINUTE } from './cypress/constants';

let CypressData: { [k: string]: any } = {};

export default defineConfig({
  e2e: {
    projectId: 'aa2v3q',
    baseUrl: 'http://localhost:3000/',
    viewportWidth: 1280,
    viewportHeight: 720,
    experimentalWebKitSupport: true,
    supportFile: 'cypress/support/commands.ts',
    env: {
      idirLoginUrl: 'https://logontest7.gov.bc.ca',
      businessBceIdLoginUrl: 'https://logontest7.gov.bc.ca',
      // The client id the app under test runs with: process env (CI) or .env (local).
      KEYCLOAK_CLIENT_ID: loadEnv('development', __dirname, 'VITE_').VITE_KEYCLOAK_CLIENT_ID
    },
    specPattern: [
      // Cucumber feature files
      '**/smoke-test-*/*.feature',
      // Cypress tests
      '**/31-create-a-class-seedlot-pli.cy.ts',
      '**/32-a-class-seedlot-reg-form-orchard.cy.ts',
      '**/33-a-class-seedlot-reg-form-parent-tree-part-1.cy.ts',
      '**/34-a-class-seedlot-reg-form-parent-tree-part-2.cy.ts',
      '**/35-a-class-seedlot-reg-form-parent-tree-part-3.cy.ts'
    ],
    chromeWebSecurity: false,
    retries: {
      runMode: 0
    },
    defaultCommandTimeout: ONE_MINUTE,
    video: true,
    async setupNodeEvents(on, config) {
      codeCoverageTask(on, config);
      cypressSplit(on, config);
      await addCucumberPreprocessorPlugin(on, config);
      // implement node event listeners here
      on(
        'file:preprocessor',
        createBundler({ plugins: [createEsbuildPlugin(config)] })
      );
      on('task', {
        log(args) {
          // eslint-disable-next-line no-console
          console.log(...args);
          return null;
        },
        setData(keyValuePair) {
          if (!Array.isArray(keyValuePair) || keyValuePair.length !== 2) {
            return null;
          }
          const key = keyValuePair[0];
          const value = keyValuePair[1];
          CypressData = Object.assign(CypressData, { [key]: value });

          return null;
        },
        getData(key) {
          if (CypressData[key]) {
            return CypressData[key];
          }
          return '';
        }
      });

      // It's IMPORTANT to return the config object
      // with any changed environment variables
      return config;
    }
  }
});
