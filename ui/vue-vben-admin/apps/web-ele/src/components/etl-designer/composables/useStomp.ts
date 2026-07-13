/**
 * STOMP over WebSocket 连接管理（单例）
 *
 * 后端协议：Spring STOMP + SockJS
 *   端点：/socket（SockJS fallback）
 *   消息代理前缀：/topic
 *   应用前缀：/app
 *   用户前缀：/user
 *
 * 用法：
 *   const { subscribe, connected } = useStomp();
 *   const unsub = subscribe('/topic/my-dest', (msg) => { ... });
 *   onBeforeUnmount(() => unsub());
 */
import { onBeforeUnmount, ref } from 'vue';
import { Client, type IMessage } from '@stomp/stompjs';
import { useAccessStore } from '@vben/stores';
import SockJS from 'sockjs-client';

// ── 单例状态 ──────────────────────────────────────────────────────────────
let client: Client | null = null;
const connected = ref(false);
const subscriberCount = ref(0);
/** 连接建立前的待订阅队列（修复多订阅并发覆盖 bug） */
const pendingSubscriptions: Array<() => void> = [];
const DEBUG_STOMP = true;

function stompLog(message: string, ...args: any[]) {
  if (DEBUG_STOMP) {
    console.info(`[STOMP] ${message}`, ...args);
  }
}

function getApiBase(): string {
  // 复用 requestClient 的 baseURL，将 http(s) 替换为当前页面的 origin
  // 开发环境走代理，SockJS 相对路径即可
  return '';
}

function getSocketUrl() {
  const accessStore = useAccessStore();
  const socketUrl = `${getApiBase()}/socket`;
  const hasToken = Boolean(accessStore.accessToken);
  if (!accessStore.accessToken) {
    return { hasToken, url: socketUrl };
  }
  const params = new URLSearchParams();
  params.set('Authorization', `Bearer ${accessStore.accessToken}`);
  return { hasToken, url: `${socketUrl}?${params.toString()}` };
}

function ensureClient(): Client {
  if (client) return client;

  client = new Client({
    webSocketFactory: () => {
      const socket = getSocketUrl();
      stompLog('open socket', {
        hasToken: socket.hasToken,
        url: socket.hasToken ? `${getApiBase()}/socket?Authorization=***` : socket.url,
      });
      return new SockJS(socket.url);
    },
    reconnectDelay: 5000,
    heartbeatIncoming: 10_000,
    heartbeatOutgoing: 10_000,
    debug: () => {
      // 静默 STOMP 内部日志，调试时可打开
    },
    onConnect: () => {
      stompLog('connected');
      connected.value = true;
      // 刷新待订阅队列
      while (pendingSubscriptions.length > 0) {
        const fn = pendingSubscriptions.shift()!;
        fn();
      }
    },
    onDisconnect: () => {
      stompLog('disconnected');
      connected.value = false;
    },
    onWebSocketClose: (event) => {
      stompLog('websocket closed', {
        code: event.code,
        reason: event.reason,
        wasClean: event.wasClean,
      });
    },
    onWebSocketError: (event) => {
      stompLog('websocket error', event);
    },
    onStompError: (frame) => {
      console.warn('[STOMP] error:', frame.headers['message']);
    },
  });

  client.activate();
  return client;
}

// ── 对外 API ──────────────────────────────────────────────────────────────

/**
 * 订阅一个 STOMP destination，返回取消订阅函数。
 * 组件 unmount 时自动取消订阅。
 */
function subscribe(
  destination: string,
  callback: (body: any, headers: Record<string, string>) => void,
): () => void {
  const c = ensureClient();
  subscriberCount.value++;

  // 如果 client 尚未连接，等连接成功后再订阅
  let subscription: { unsubscribe: () => void } | null = null;

  const doSubscribe = () => {
    stompLog('subscribe', destination);
    subscription = c.subscribe(destination, (msg: IMessage) => {
      let body: any;
      try {
        body = JSON.parse(msg.body);
      } catch {
        body = msg.body;
      }
      stompLog('message received', {
        body,
        destination,
        headers: msg.headers,
      });
      callback(body, msg.headers as Record<string, string>);
    });
  };

  if (c.connected) {
    doSubscribe();
  } else {
    // 将待订阅回调加入队列，避免覆盖 c.onConnect（多订阅并发 bug）
    stompLog('queue subscription until connected', destination);
    pendingSubscriptions.push(doSubscribe);
  }

  const unsubscribe = () => {
    stompLog('unsubscribe', destination);
    // 从待订阅队列中移除（尚未连接时取消订阅的情况）
    const pendingIdx = pendingSubscriptions.indexOf(doSubscribe);
    if (pendingIdx > -1) {
      pendingSubscriptions.splice(pendingIdx, 1);
    }
    subscription?.unsubscribe();
    subscriberCount.value--;
    // 如果没有订阅者了，延迟后断开连接
    if (subscriberCount.value <= 0 && client) {
      setTimeout(() => {
        if (subscriberCount.value <= 0 && client) {
          client.deactivate();
          client = null;
          connected.value = false;
        }
      }, 3000);
    }
  };

  return unsubscribe;
}

/**
 * Vue composable 封装 — 组件卸载时自动清理订阅
 */
export function useStomp() {
  const localSubscriptions: Array<() => void> = [];

  function subscribeWithAutoCleanup(
    destination: string,
    callback: (body: any, headers: Record<string, string>) => void,
  ): () => void {
    const unsub = subscribe(destination, callback);
    localSubscriptions.push(unsub);
    return unsub;
  }

  onBeforeUnmount(() => {
    for (const unsub of localSubscriptions) {
      unsub();
    }
    localSubscriptions.length = 0;
  });

  return {
    subscribe: subscribeWithAutoCleanup,
    connected,
  };
}
