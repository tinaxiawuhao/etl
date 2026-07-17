import type { RouteRecordRaw } from 'vue-router';

import { BasicLayout } from '#/layouts';
import { $t } from '#/locales';

const etlDesign = () => import('#/views/etl-designer/design.vue');
const etlCanvas = () => import('#/views/etl-designer/canvas/design.vue');
const etlDeploy = () => import('#/views/etl-designer/deploy.vue');
const etlLineage = () => import('#/views/etl-designer/lineage/index.vue');
const etlTrace = () => import('#/views/etl-designer/trace/index.vue');
const datasource = () => import('#/views/etl-designer/basic/datasource.vue');
const ftp = () => import('#/views/etl-designer/basic/ftp.vue');
const project = () => import('#/views/etl-designer/basic/project.vue');
const metadata = () => import('#/views/etl-designer/basic/metadata.vue');
const privilege = () => import('#/views/etl-designer/auth/privilege.vue');
const application = () => import('#/views/etl-designer/auth/application.vue');
const taskBatch = () => import('#/views/etl-designer/task/batch.vue');
const taskStreaming = () => import('#/views/etl-designer/task/streaming.vue');
const taskProcess = () => import('#/views/etl-designer/task/process.vue');

const routes: RouteRecordRaw[] = [
  {
    component: BasicLayout,
    meta: {
      icon: 'lucide:server',
      order: 10,
      title: $t('page.etlDesigner.basic.title'),
    },
    name: 'BasicManagement',
    path: '/basic',
    children: [
      {
        component: project,
        meta: {
          authority: ['PROJECT', 'ROOT'],
          icon: 'lucide:folder-kanban',
          title: $t('page.etlDesigner.basic.project'),
        },
        name: 'BasicProject',
        path: '/basic-project',
      },
      {
        component: datasource,
        meta: {
          authority: ['DATASOURCE', 'ROOT'],
          icon: 'lucide:database',
          title: $t('page.etlDesigner.basic.datasource'),
        },
        name: 'BasicDatasource',
        path: '/basic-datasource',
      },
      {
        component: ftp,
        meta: {
          authority: ['FTP', 'ROOT'],
          icon: 'lucide:hard-drive',
          title: $t('page.etlDesigner.basic.ftp'),
        },
        name: 'BasicFtp',
        path: '/basic-ftp',
      },
      {
        component: metadata,
        meta: {
          authority: ['METADATA', 'ROOT'],
          icon: 'lucide:table-2',
          title: $t('page.etlDesigner.basic.metadata'),
        },
        name: 'BasicMetadata',
        path: '/basic-metadata',
      },
    ],
  },
  {
    component: BasicLayout,
    meta: {
      icon: 'lucide:shield-check',
      order: 40,
      title: $t('page.etlDesigner.auth.title'),
    },
    name: 'AuthManagement',
    path: '/auth-management',
    children: [
      {
        component: application,
        meta: {
          authority: ['APPLY', 'ROOT'],
          icon: 'lucide:key-round',
          title: $t('page.etlDesigner.auth.application'),
        },
        name: 'AuthApplication',
        path: '/auth-application',
      },
      {
        component: privilege,
        meta: {
          authority: ['PRIVILEGE', 'ROOT'],
          icon: 'lucide:badge-check',
          title: $t('page.etlDesigner.auth.privilege'),
        },
        name: 'AuthPrivilege',
        path: '/auth-privilege',
      },
    ],
  },
  {
    component: BasicLayout,
    meta: {
      icon: 'lucide:workflow',
      order: 20,
      title: $t('page.etlDesigner.etl.title'),
    },
    name: 'EtlManagement',
    path: '/etl',
    children: [
      {
        component: etlDesign,
        meta: {
          authority: ['DESIGNER', 'ROOT'],
          icon: 'lucide:pencil-ruler',
          title: $t('page.etlDesigner.etl.design'),
        },
        name: 'EtlDesign',
        path: '/etl-design',
      },
      {
        component: etlCanvas,
        meta: {
          authority: ['DESIGNER', 'ROOT'],
          icon: 'lucide:pencil-ruler',
          title: ':name',
          hideInMenu: true,
        },
        name: 'EtlCanvas',
        path: '/etl-design/canvas',
      },
      {
        component: etlDeploy,
        meta: {
          authority: ['PUBLISH', 'ROOT'],
          icon: 'lucide:send',
          title: $t('page.etlDesigner.etl.deploy'),
        },
        name: 'EtlDeploy',
        path: '/etl-deploy',
      },
      {
        component: etlLineage,
        meta: {
          authority: ['LINEAGE', 'ROOT'],
          icon: 'lucide:network',
          title: $t('page.etlDesigner.etl.lineage'),
        },
        name: 'EtlLineage',
        path: '/etl-lineage',
      },
      {
        component: etlTrace,
        meta: {
          authority: ['TRACE', 'ROOT'],
          icon: 'lucide:scan-search',
          title: $t('page.etlDesigner.etl.trace'),
        },
        name: 'EtlTrace',
        path: '/etl-trace',
      },
    ],
  },
  {
    component: BasicLayout,
    meta: {
      icon: 'lucide:list-checks',
      order: 30,
      title: $t('page.etlDesigner.task.title'),
    },
    name: 'TaskManagement',
    path: '/task',
    children: [
      {
        component: taskBatch,
        meta: {
          authority: ['BATCH', 'ROOT'],
          icon: 'lucide:calendar-clock',
          title: $t('page.etlDesigner.task.batch'),
        },
        name: 'TaskBatch',
        path: '/task-batch',
      },
      {
        component: taskStreaming,
        meta: {
          authority: ['STREAMING', 'ROOT'],
          icon: 'lucide:radio-tower',
          title: $t('page.etlDesigner.task.streaming'),
        },
        name: 'TaskStreaming',
        path: '/task-streaming',
      },
      {
        component: taskProcess,
        meta: {
          authority: ['PROCESS', 'ROOT'],
          icon: 'lucide:activity',
          title: $t('page.etlDesigner.task.instance'),
        },
        name: 'RunningProcess',
        path: '/running-process',
      },
    ],
  },
];

export default routes;
