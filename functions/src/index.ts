import * as admin from "firebase-admin";


admin.initializeApp();

export {
  onNotificationCreated,
  cleanupOrphanedTokens,
  sendNotificationSecure,
  sendBatchNotificationsSecure,
} from "./notifications";
export {
  boostEventWithCredit,
  anonymizeRatingSecure,
  revealRatingSecure,
  mergeDuplicateConversations,
} from "./app-integrity-functions";
export { onRatingCreated, onRatingUpdated } from "./rating-triggers";
export { recordAdWatchSecure } from "./ad-watch";
export { migratePrivacySplitBackfill } from "./privacy-migration";
export {
  onEventCreatedNotifyZone,
  onEventRatableReminder,
  onFeedPostCreated,
  onParticipantApproved,
  onEventCreatedValidation,
  onCheckInCreated
} from "./event-triggers";
export { 
  onUserCreated, 
  redeemFounderCode, 
  validateAndGrantPurchase,
  issueReauthToken,
  syncEmailVerificationOnSignIn,
  scheduledEmailVerificationSync 
} from "./user-lifecycle";
export { cleanupUsersDatabase, createPromoCode, createCampaign, toggleCampaignActive, setAdminUser } from "./admin-functions";
export { checkRateLimitGuard, scheduledRateLimitCleanup, recordProfileView } from "./security-functions";
export { geocodeExternalLocation } from "./external-event-geocoder";
export { setupExternalEventBot, addExternalSource, removeExternalSource, listExternalSources } from "./external-event-sources";
export { scheduledCheckExternalSources, runSchedulerNow } from "./external-event-scheduler";
export { publishExternalEvent, listPendingExternalEvents, approveExternalEvent, rejectExternalEvent, processInstagramUrl } from "./external-event-admin-workflow";
export { listCreatedExternalEvents, deleteExternalEvent } from "./external-event-admin-workflow";
export { repairCorruptedConversations, deleteConversationSecure } from "./conversation-cleanup";
export { cleanupExpiredSocialAudit } from "./social-audit-cleanup";
export { deleteUserAccount } from "./user-deletion";


/**
 * =====================================================
 * 🤝 SISTEMA DE AMISTADES V2 - CANÓNICO
 * =====================================================
 * Se ha migrado a V2 para garantizar la integridad de datos
 * y escalabilidad. Las funciones V1 han sido deprecadas.
 */

import {
  sendFriendRequestV2,
  acceptFriendRequestV2,
  rejectFriendRequestV2,
  removeFriendV2,
  cancelFriendRequestV2,
  verifySocialSystemConsistency,
  repairUserCounters,
  getDiscoverySuggestionsV2,
  migrateLegacyToV2,
  repairGhostCounters
} from "./socialSystemV2";

export {
  sendFriendRequestV2,
  acceptFriendRequestV2,
  rejectFriendRequestV2,
  removeFriendV2,
  cancelFriendRequestV2,
  verifySocialSystemConsistency,
  repairUserCounters,
  getDiscoverySuggestionsV2,
  migrateLegacyToV2,
  repairGhostCounters
};
