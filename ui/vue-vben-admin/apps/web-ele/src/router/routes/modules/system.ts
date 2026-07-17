import type { RouteRecordRaw } from 'vue-router';

import { BasicLayout } from '#/layouts';
import { $t } from '#/locales';

const dictionary = () => import('#/views/etl-designer/system/dictionary.vue');
const promptTemplate = () =>
  import('#/views/etl-designer/system/prompt-template.vue');
const configCenter = () =>
  import('#/views/etl-designer/system/config-center.vue');
const user = () => import('#/views/etl-designer/system/user.vue');

const routes: RouteRecordRaw[] = [
  {
    component: BasicLayout,
    meta: {
      icon: 'lucide:settings',
      order: 50,
      title: $t('page.etlDesigner.system.title'),
    },
    name: 'SystemManagement',
    path: '/system',
    children: [
      {
        component: dictionary,
        meta: {
          authority: ['DICTIONARY', 'ROOT'],
          icon: 'lucide:book-marked',
          title: $t('page.etlDesigner.basic.dictionary'),
        },
        name: 'SystemDictionary',
        path: '/system-dictionary',
      },
      {
        component: promptTemplate,
        meta: {
          authority: ['PROMPT_TEMPLATE', 'ROOT'],
          icon: 'lucide:file-text',
          title: $t('page.etlDesigner.basic.promptTemplate'),
        },
        name: 'SystemPromptTemplate',
        path: '/system-prompt-template',
      },
      {
        component: configCenter,
        meta: {
          authority: ['CONFIG', 'ROOT'],
          icon: 'lucide:settings-2',
          title: $t('page.etlDesigner.system.configCenter'),
        },
        name: 'SystemConfigCenter',
        path: '/system-config',
      },
      {
        component: user,
        meta: {
          authority: ['USER', 'ROOT'],
          icon: 'lucide:user-round',
          title: $t('page.etlDesigner.auth.user'),
        },
        name: 'SystemUser',
        path: '/system-user',
      },
    ],
  },
];

export default routes;
