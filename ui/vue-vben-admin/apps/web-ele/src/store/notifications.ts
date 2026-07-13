import type { NotificationItem } from '@vben/layouts';

import { computed, ref } from 'vue';

import { defineStore } from 'pinia';

export const useNotificationStore = defineStore('notifications', () => {
  const items = ref<NotificationItem[]>([]);
  const hasUnread = computed(() => items.value.some((item) => !item.isRead));
  let seed = 0;

  function add(item: Omit<NotificationItem, 'id'> & { id?: number | string }) {
    const notification = {
      ...item,
      id: item.id ?? `notification-${Date.now()}-${seed++}`,
    };
    items.value.unshift(notification);
    console.info('[NotificationStore] add', {
      latest: notification,
      total: items.value.length,
      unread: items.value.filter((entry) => !entry.isRead).length,
    });
  }

  function clear() {
    items.value = [];
  }

  function markAllRead() {
    items.value.forEach((item) => (item.isRead = true));
  }

  function markRead(id: number | string) {
    const item = items.value.find((entry) => entry.id === id);
    if (item) {
      item.isRead = true;
    }
  }

  function $reset() {
    items.value = [];
    seed = 0;
  }

  return {
    $reset,
    add,
    clear,
    hasUnread,
    items,
    markAllRead,
    markRead,
  };
});
