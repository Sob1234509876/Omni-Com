import { readonly, ref } from "vue";
import type { Ref } from "vue";
import { getRequest, getMyRequestIds } from "../api/osc";
import { decodeJwtSubject } from "../stores/session";

/** 未处理（PENDING）请求数：导航徽标与请求页共享的模块级计数 */
const count = ref(0);

export function setPendingRequests(value: number): void {
  count.value = value;
}

export function pendingRequestsRef(): Readonly<Ref<number>> {
  return readonly(count);
}

/**
 * 只统计「需要我处理」的待处理请求：好友请求=我是目标（发出的不算）；
 * 加群请求能出现在列表里就说明我是房主/管理员（服务端 canSeeRequest 已过滤）。
 * 登录后与收到 request 事件时调用，徽标不必等用户打开请求页才出现。
 */
export async function refreshPendingRequests(jwt: string): Promise<number> {
  const myId = decodeJwtSubject(jwt);
  const ids = await getMyRequestIds(jwt);
  let pending = 0;

  for (const id of ids) {
    try {
      const request = await getRequest(jwt, id);
      const needsMe =
        request.type === "BE_FRIENDS"
          ? request.targetId === myId
          : true; /* JOIN_ROOM：可见者即处理人 */
      if (request.status === "PENDING" && needsMe) pending += 1;
    } catch {
      /* 无权查看的请求 ID（普通成员收到加群请求）——跳过 */
    }
  }

  setPendingRequests(pending);
  return pending;
}
