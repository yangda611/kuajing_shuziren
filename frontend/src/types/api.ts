/** 统一 API 返回体 */
export interface ApiResult<T = unknown> {
  code: number
  message: string
  data: T
}

/** 分页返回体 */
export interface PageResult<T> extends ApiResult<T[]> {
  total: number
  pageNo: number
  pageSize: number
}

/** 登录/注册返回 */
export interface LoginResult {
  userId: number
  phone: string
  token: string
}

/** 用户信息 */
export interface UserVO {
  id: number
  phone: string
  nickname: string
  avatar: string
  status: number
  role: string
  admin: boolean
  superAdmin: boolean
}

/** 素材 */
export interface MaterialVO {
  id: number
  userId: number
  ownerUserId: number
  type: string
  scope: string
  category: string
  displayName: string
  url: string
  storageKey: string
  bucket: string
  sizeBytes: number
  etag: string
  mimeType: string
  thumbnailUrl: string
  status: string
  sortOrder: number
  tags: string
  durationSeconds: number
  expireTime: string
  createTime: string
}

export interface MaterialUsageVO {
  avatarVideoLimit: number
  audioLimit: number
  avatarVideosUsed: number
  audiosUsed: number
}

/** 内容草稿 */
export interface ContentDraftVO {
  id: number
  userId: number
  traceId: string
  sourceType: string
  referenceUrl: string
  videoTitle: string
  author: string
  rawText: string
  rewrittenText: string
  optimizationPlatform: string
  legalReviewStatus: string
  legalReviewComment: string
  language: string
  wordCount: number
  pipelineMode: string
}

/** 音色档案 */
export interface VoiceProfileVO {
  id: number
  userId: number
  name: string
  sourceMaterialId: number
  supportedLanguages: string
  provider: string
  providerVoiceId: string
  status: string
}

/** 配音片段 */
export interface VoiceClipVO {
  id: number
  traceId: string
  contentDraftId: number
  voiceProfileId: number
  emotion: string
  emotionWeight: number
  speed: number
  language: string
  audioUrl: string
  status: string
  expireTime: string
}

/** 数字人形象档案 */
export interface AvatarProfileVO {
  id: number
  userId: number
  name: string
  sourceMaterialId: number
  provider: string
  providerAvatarId: string
  status: string
}

/** 数字人口播片段 */
export interface AvatarClipVO {
  id: number
  traceId: string
  voiceClipId: number
  avatarProfileId: number
  videoUrl: string
  status: string
  expireTime: string
}

/** 成片合成作品 */
export interface ComposeWorkVO {
  id: number
  traceId: string
  avatarClipId: number
  coverTitle: string
  coverSubtitle: string
  subtitleText: string
  subtitleLanguage: string
  bgmMaterialId: number
  templateCode: string
  smartClipEnabled: boolean
  finalVideoUrl: string
  status: string
  expireTime: string
}

/** 平台发布账号 */
export interface PublishAccountVO {
  id: number
  userId: number
  platform: string
  platformAccountId: string
  status: string
  tokenExpireTime: string
}

/** 发布任务 */
export interface PublishTaskVO {
  id: number
  traceId: string
  composeWorkId: number
  publishAccountId: number
  publishTitle: string
  hashtags: string
  publishMode: string
  platformPostId: string
  status: string
  failReason: string
}

/** 会员套餐 */
export interface PlanVO {
  code: string
  name: string
  price: number
  durationMonths: number
}

/** 会员订单 */
export interface OrderVO {
  orderNo: string
  planCode: string
  amount: number
  paidMonths: number
  giftMonths: number
  status: string
  payChannel: string
  payTradeNo: string
}

/** 会员信息 */
export interface MembershipVO {
  userId: number
  expireTime: string
  active: boolean
  status: number
}

/** 任务追踪记录 */
export interface TaskTraceVO {
  id: number
  taskType: string
  bizId: string
  status: string
  errorMessage?: string
  retryCount: number
  nextRetryTime: string
}

export interface TaskJobVO {
  id: number
  userId: number
  taskType: string
  bizId: string
  traceId: string
  payloadJson: string
  resultJson: string
  errorMessage: string
  status: string
  retryCount: number
  maxRetry: number
  nextRetryTime: string
  createTime: string
  updateTime: string
}

/** 管理员-用户含会员信息 */
export interface UserWithMembershipVO {
  id: number
  phone: string
  nickname: string
  avatar: string
  status: number
  role: string
  admin: boolean
  superAdmin: boolean
  membershipExpireTime: string
  membershipStatus: number
  membershipActive: boolean
  avatarVideoLimit: number
  audioLimit: number
  avatarVideosUsed: number
  audiosUsed: number
}

/** 管理员-订单 */
export interface AdminOrderVO {
  id: number
  orderNo: string
  userId: number
  planCode: string
  promotionId: number
  amount: number
  paidMonths: number
  giftMonths: number
  status: string
  payChannel: string
  payTradeNo: string
  payTime: string
  isMockPay: number
}

/** 营销活动 */
export interface PromotionVO {
  id: number
  code: string
  applicablePlanCode: string
  giftMonths: number
  validFrom: string
  validTo: string
  maxUsesPerUser: number
  enabled: boolean
}

export interface AdminDashboardVO {
  totalUsers: number
  adminUsers: number
  activeMembers: number
  paidOrdersToday: number
  revenueToday: number
  contentDraftsToday: number
  voiceSuccessToday: number
  avatarSuccessToday: number
  publishSuccessToday: number
  totalMaterials: number
  publishAccounts: number
  pendingTasks: number
  failedTasks: number
}
