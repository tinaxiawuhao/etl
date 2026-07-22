<script lang="ts" setup>
import { computed, ref, watch } from 'vue';
import { useRoute } from 'vue-router';

import { AuthenticationLoginExpiredModal } from '@vben/common-ui';
import { useWatermark } from '@vben/hooks';
import {
  BasicLayout,
  LockScreen,
  Notification,
  UserDropdown,
} from '@vben/layouts';
import { KeyRound } from '@vben/icons';
import { preferences } from '@vben/preferences';
import { useAccessStore, useUserStore } from '@vben/stores';

import { AiChatButton } from '#/components/ai-chat';
import ChangePasswordDialog from '#/components/change-password/ChangePasswordDialog.vue';
import { useStomp } from '#/components/etl-designer/composables';
import { useAuthStore, useNotificationStore } from '#/store';
import { formatDateTime } from '#/utils/date';
import LoginForm from '#/views/_core/authentication/login.vue';

const userStore = useUserStore();
const authStore = useAuthStore();
const accessStore = useAccessStore();
const route = useRoute();
const isCanvasRoute = computed(() => route.name === 'EtlCanvas');
const notificationStore = useNotificationStore();
const { destroyWatermark, updateWatermark } = useWatermark();
const notifications = computed(() => notificationStore.items);
const showDot = computed(() => notificationStore.hasUnread);

// ─── WebSocket 用户通知订阅 ─────────────────────────────────────────────
const { subscribe } = useStomp();

/**
 * 订阅 /user/queue/message — 后端通过 convertAndSendToUser 推送的消息
 * type 头: application_apply | application_audit | task_completed | task_failure | metadata_extract_completed | metadata_extract_failure
 */
console.info('[UserPush] register subscription /user/queue/message');
subscribe(
  '/user/queue/message',
  (body: any, headers: Record<string, string>) => {
    console.info('[UserPush] received /user/queue/message', {
      body,
      headers,
      type: headers.type ?? '',
    });

    const type = headers.type ?? '';
    const now = formatDateTime(Date.now());

    let title = '';
    let message = '';
    let avatar = '';

    switch (type) {
      case 'application_apply': {
        title = '新的权限申请';
        message = `${body.creator ?? '某用户'} 提交了权限申请${body.reason ? `：${body.reason}` : ''}`;
        avatar = 'https://api.dicebear.com/7.x/initials/svg?seed=Apply';
        break;
      }
      case 'application_audit': {
        const passed = body.auditStatus === '1';
        title = passed ? '权限申请已通过' : '权限申请被拒绝';
        message = passed ? '您的权限申请已审核通过' : '您的权限申请未通过审核';
        avatar = 'https://api.dicebear.com/7.x/initials/svg?seed=Audit';
        break;
      }
      case 'task_completed': {
        title = 'ETL 任务执行成功';
        message = `发布任务 #${body.shellPublishId ?? ''} 已成功完成`;
        avatar = 'https://api.dicebear.com/7.x/initials/svg?seed=Success';
        break;
      }
      case 'task_failure': {
        title = 'ETL 任务执行失败';
        message = `发布任务 #${body.shellPublishId ?? ''} 执行失败，请检查日志`;
        avatar = 'https://api.dicebear.com/7.x/initials/svg?seed=Error';
        break;
      }
      case 'metadata_extract_completed': {
        title = '元数据提取完成';
        message = `${body.datasourceName ?? `数据源 #${body.datasourceId ?? ''}`} 已完成提取：表 ${body.tableCount ?? 0} 张，字段 ${body.fieldCount ?? 0} 个`;
        avatar = 'https://api.dicebear.com/7.x/initials/svg?seed=Metadata';
        break;
      }
      case 'metadata_extract_failure': {
        title = '元数据提取失败';
        message = `${body.datasourceName ?? `数据源 #${body.datasourceId ?? ''}`} 提取失败${body.message ? `：${body.message}` : ''}`;
        avatar = 'https://api.dicebear.com/7.x/initials/svg?seed=MetadataError';
        break;
      }
      default: {
        title = '系统通知';
        message = JSON.stringify(body).slice(0, 100);
        avatar = 'https://api.dicebear.com/7.x/initials/svg?seed=System';
      }
    }

    notificationStore.add({
      avatar,
      date: now,
      id: `${type || 'system'}-${body.requestId ?? body.datasourceId ?? Date.now()}`,
      isRead: false,
      message,
      title,
    });
  },
);

watch(
  () => notificationStore.items.length,
  (length) => {
    console.info('[UserPush] notification list length changed', {
      length,
      titles: notificationStore.items.map((item) => item.title),
    });
  },
);

const changePasswordVisible = ref(false);

const menus = computed(() => [
  {
    handler: () => {
      changePasswordVisible.value = true;
    },
    icon: KeyRound,
    text: '修改密码',
  },
]);

const avatar = computed(() => {
  return userStore.userInfo?.avatar ?? preferences.app.defaultAvatar;
});

async function handleLogout() {
  await authStore.logout(false);
}

function handleNoticeClear() {
  notificationStore.clear();
}

function markRead(id: number | string) {
  notificationStore.markRead(id);
}

function handleMakeAll() {
  notificationStore.markAllRead();
}
watch(
  () => preferences.app.watermark,
  async (enable) => {
    if (enable) {
      await updateWatermark({
        content: `${userStore.userInfo?.username}`,
      });
    } else {
      destroyWatermark();
    }
  },
  {
    immediate: true,
  },
);
</script>

<template>
  <BasicLayout @clear-preferences-and-logout="handleLogout">
    <template #header-right-60>
      <AiChatButton v-if="!isCanvasRoute" />
    </template>
    <template #user-dropdown>
      <UserDropdown
        :avatar
        :menus
        :text="userStore.userInfo?.realName"
        :description="userStore.userInfo?.username"
        tag-text="Pro"
        @logout="handleLogout"
      />
    </template>
    <template #notification>
      <Notification
        :dot="showDot"
        :notifications="notifications"
        @clear="handleNoticeClear"
        @make-all="handleMakeAll"
        @read="(item) => item.id && markRead(item.id)"
      />
    </template>
    <template #extra>
      <AuthenticationLoginExpiredModal
        v-model:open="accessStore.loginExpired"
        :avatar
      >
        <LoginForm />
      </AuthenticationLoginExpiredModal>
      <ChangePasswordDialog v-model="changePasswordVisible" />
    </template>
    <template #lock-screen>
      <LockScreen :avatar @to-login="handleLogout" />
    </template>
  </BasicLayout>
</template>
