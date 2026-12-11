import { ApiError, buildUrl, requestEmpty, requestJson, requestText } from "./client";
import { endpoints } from "./endpoints";
import type { Gender, OsaUserView } from "./types";

export async function whoami(jwt: string): Promise<OsaUserView> {
  return await requestJson<OsaUserView>(endpoints.whoami, { jwt });
}

export async function searchByUsername(
  username: string,
): Promise<OsaUserView[]> {
  return await requestJson<OsaUserView[]>(endpoints.userSearch, {
    query: { username },
  });
}

export async function getPublicProfile(id: string): Promise<OsaUserView> {
  return await requestJson<OsaUserView>(endpoints.publicProfile, {
    query: { id },
  });
}

export interface ProfileUpdateInput {
  username: string;
  /** true = 敏感模式（changeSensitiveField=true）：改密码/邮箱，需旧密码 */
  sensitive: boolean;
  oldPassword?: string;
  newPassword?: string;
  /** 可选，留空则不改 */
  email?: string;
}

/**
 * 双模式改资料。两种模式 body.username/body.authorities 都必填；
 * authorities 必填但被服务器覆盖（契约如此），恒传空串；
 * 字段名带 body. 点前缀（Spring 属性路径绑定，契约为 OsaApiStringUserSecurePair）。
 */
export async function updateProfile(
  jwt: string,
  input: ProfileUpdateInput,
): Promise<void> {
  const body: Record<string, string> = {
    "body.username": input.username,
    "body.authorities": "",
  };
  if (input.sensitive) {
    body["changeSensitiveField"] = "true";
    body["password"] = input.oldPassword ?? "";
    body["body.password"] = input.newPassword ?? "";
    if (input.email !== undefined && input.email !== "") {
      body["body.email"] = input.email;
    }
  }
  await requestEmpty(endpoints.profileUpdate, { method: "POST", body, jwt });
}

export async function uploadAvatar(jwt: string, file: File): Promise<void> {
  const form = new FormData();
  form.append("avatar", file);
  await requestEmpty(endpoints.avatarUpload, {
    method: "POST",
    body: form,
    jwt,
  });
}

export async function updateAvatar(jwt: string, file: File): Promise<void> {
  const form = new FormData();
  form.append("avatar", file);
  await requestEmpty(endpoints.avatarUpdate, {
    method: "POST",
    body: form,
    jwt,
  });
}

export async function deleteAvatar(jwt: string): Promise<void> {
  await requestEmpty(endpoints.avatarDelete, { method: "DELETE", jwt });
}

/** 个人简介（Markdown 纯文本）；无简介时服务端 404（description "Bio not found"） */
export async function getBio(id: number): Promise<string> {
  return await requestText(endpoints.publicProfileBio, {
    query: { id: String(id) },
  });
}

/** 上传个人简介（.md 文本，multipart 字段 file；服务端拒绝空内容，上限 256KB） */
export async function uploadBio(jwt: string, file: File): Promise<void> {
  const form = new FormData();
  form.append("file", file);
  await requestEmpty(endpoints.profileBioUpdate, {
    method: "POST",
    body: form,
    jwt,
  });
}

/**
 * 清空个人简介。本来就没有介绍时服务端回 404（description "Bio not found"），
 * 对"清空"来说这已经是目标状态，同样按成功处理；其余错误原样抛出。
 */
export async function deleteBio(jwt: string): Promise<void> {
  try {
    await requestEmpty(endpoints.profileBioDelete, { method: "DELETE", jwt });
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      return;
    }
    throw error;
  }
}

/**
 * 背景图公开地址（<img>/background-image 直用）。地址已带 ?id=，
 * 调用方加 cache-bust 参数请走 withCacheBust（它负责判断该接 ? 还是 &）。
 */
export function getBackgroundUrl(id: number): string {
  return buildUrl(endpoints.publicProfileBackground, { id: String(id) });
}

/** 上传背景图（multipart 字段 file，image/*，服务端限 8MB） */
export async function uploadBackground(jwt: string, file: File): Promise<void> {
  const form = new FormData();
  form.append("file", file);
  await requestEmpty(endpoints.profileBackgroundUpdate, {
    method: "POST",
    body: form,
    jwt,
  });
}

/** 删除背景图；无背景图时服务端 404 */
export async function deleteBackground(jwt: string): Promise<void> {
  await requestEmpty(endpoints.profileBackgroundDelete, {
    method: "DELETE",
    jwt,
  });
}

export interface ProfileDetailsInput {
  gender: Gender | null;
  /** yyyy-MM-dd；null = 清空 */
  birthday: string | null;
}

/** 保存性别与生日（JSON body，两字段都传，不需要旧密码） */
export async function updateDetails(
  jwt: string,
  payload: ProfileDetailsInput,
): Promise<void> {
  await requestEmpty(endpoints.profileDetailsUpdate, {
    method: "POST",
    json: payload,
    jwt,
  });
}

export interface EmailChangeInput {
  oldPassword: string;
  email: string;
}

/** 修改邮箱（JSON body，需旧密码） */
export async function updateEmail(
  jwt: string,
  payload: EmailChangeInput,
): Promise<void> {
  await requestEmpty(endpoints.profileEmailUpdate, {
    method: "POST",
    json: payload,
    jwt,
  });
}

export interface PasswordChangeInput {
  oldPassword: string;
  newPassword: string;
}

/** 修改密码（JSON body，需旧密码） */
export async function updatePassword(
  jwt: string,
  payload: PasswordChangeInput,
): Promise<void> {
  await requestEmpty(endpoints.profilePasswordUpdate, {
    method: "POST",
    json: payload,
    jwt,
  });
}
