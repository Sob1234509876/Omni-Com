/** OSA 服务端全部端点（路径唯一出处，全部带 /osa 服务缩写段，对接 osa-server 契约 1.1a） */
export const endpoints = {
  registerEmail: "/anonymous/osa/register/email",
  register: "/anonymous/osa/register",
  login: "/anonymous/osa/login",
  publicProfile: "/public/osa/profile",
  publicAvatar: "/public/osa/avatar",
  userSearch: "/public/osa/user/search",
  whoami: "/private/osa/whoami",
  profileUpdate: "/private/osa/profile/update",
  avatarUpload: "/private/osa/avatar/upload",
  avatarUpdate: "/private/osa/avatar/update",
  profileDelete: "/private/osa/profile/delete",
  avatarDelete: "/private/osa/avatar/delete",
} as const;
