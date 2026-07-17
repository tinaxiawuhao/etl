import { initPreferences, updatePreferences } from '@vben/preferences';
import { unmountGlobalLoading } from '@vben/utils';

import { overridesPreferences } from './preferences';

async function initApplication() {
  const env = import.meta.env.PROD ? 'prod' : 'dev';
  const appVersion = import.meta.env.VITE_APP_VERSION;
  const namespace = `${import.meta.env.VITE_APP_NAMESPACE}-${appVersion}-${env}`;

  await initPreferences({
    namespace,
    overrides: overridesPreferences,
  });

  updatePreferences({
    app: {
      name: import.meta.env.VITE_APP_TITLE,
    },
    logo: {
      source: '/logo/shield-logo.svg',
    },
    theme: {
      mode: 'light',
      semiDarkHeader: false,
      semiDarkSidebar: false,
      builtinType: 'default',
      radius: '0.75',
    },
  });

  const { bootstrap } = await import('./bootstrap');
  await bootstrap(namespace);

  unmountGlobalLoading();
}

initApplication();
