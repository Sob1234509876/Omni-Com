/** 性别取值（契约 /private/osa/profile/details 的 gender 字段） */
export type Gender = "male" | "female" | "other";

/**
 * 服务端脱敏后的用户形状（osa-api OsaApiUser 的 JSON）。
 * 三个字段是脱敏假值，界面不得当真值使用：password 恒为单空格、
 * authorities 恒为 []、email 为 m***@domain 遮盖（旧用户可能为 null）。
 * gender/birthday 为资料扩展字段：后端可能不下发（undefined 视为未设置）。
 */
export interface OsaUserView {
  id: number;
  username: string;
  password: string;
  email: string | null;
  authorities: { authority: string }[];
  accountNonExpired: boolean;
  accountNonLocked: boolean;
  credentialsNonExpired: boolean;
  enabled: boolean;
  gender?: Gender | null;
  /** yyyy-MM-dd；null/undefined 视为未设置 */
  birthday?: string | null;
}
