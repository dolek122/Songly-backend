package com.songly.notification;

import com.songly.community.CommunityBanAppealAcceptedEvent;
import com.songly.community.CommunityBanAppealEscalationAcceptedEvent;
import com.songly.community.CommunityBanAppealEscalationRejectedEvent;
import com.songly.community.CommunityBanAppealRejectedEvent;
import com.songly.community.CommunityBanAppealSubmittedEvent;
import com.songly.community.CommunityMemberBannedEvent;
import com.songly.community.CommunityMemberJoinedEvent;
import com.songly.community.CommunityMemberRoleChangedEvent;
import com.songly.community.CommunityMembership;
import com.songly.content.CommentRemovedEvent;
import com.songly.content.CommentReportDismissedEvent;
import com.songly.content.CommentReportedEvent;
import com.songly.content.CommunityCommentRemovedEvent;
import com.songly.content.CommunityPostRemovedEvent;
import com.songly.content.PostCommentedEvent;
import com.songly.content.PostLikedEvent;
import com.songly.content.PostReportDismissedEvent;
import com.songly.content.PostRemovedEvent;
import com.songly.content.PostReportedEvent;
import com.songly.content.PostSharedEvent;
import com.songly.identity.AdminDirectory;
import com.songly.social.FriendRequestAcceptedEvent;
import com.songly.social.FriendRequestSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class NotificationEventListener {

	private final NotificationService notificationService;
	private final CommunityMembership communityMembership;
	private final AdminDirectory adminDirectory;

	NotificationEventListener(NotificationService notificationService, CommunityMembership communityMembership,
			AdminDirectory adminDirectory) {
		this.notificationService = notificationService;
		this.communityMembership = communityMembership;
		this.adminDirectory = adminDirectory;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPostLiked(PostLikedEvent event) {
		notificationService.record(event.postAuthorId(), event.likerId(), NotificationType.POST_LIKED, event.postId(),
				event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPostCommented(PostCommentedEvent event) {
		notificationService.record(event.postAuthorId(), event.commentAuthorId(), NotificationType.POST_COMMENTED,
				event.postId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPostShared(PostSharedEvent event) {
		notificationService.record(event.postAuthorId(), event.sharerId(), NotificationType.POST_SHARED, event.postId(),
				event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onFriendRequestSent(FriendRequestSentEvent event) {
		notificationService.record(event.addresseeId(), event.requesterId(), NotificationType.FRIEND_REQUEST_RECEIVED,
				event.requestId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onFriendRequestAccepted(FriendRequestAcceptedEvent event) {
		notificationService.record(event.requesterId(), event.addresseeId(), NotificationType.FRIEND_REQUEST_ACCEPTED,
				event.requestId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onCommunityMemberJoined(CommunityMemberJoinedEvent event) {
		notificationService.record(event.ownerId(), event.memberId(), NotificationType.COMMUNITY_MEMBER_JOINED,
				event.communityId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onCommunityMemberBanned(CommunityMemberBannedEvent event) {
		notificationService.record(event.userId(), event.moderatorId(), NotificationType.COMMUNITY_BANNED,
				event.communityId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onCommunityPostRemoved(CommunityPostRemovedEvent event) {
		notificationService.record(event.postAuthorId(), event.moderatorId(), NotificationType.COMMUNITY_POST_REMOVED,
				event.communityId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPostRemoved(PostRemovedEvent event) {
		notificationService.record(event.postAuthorId(), event.moderatorId(), NotificationType.POST_REMOVED,
				event.postId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onCommunityCommentRemoved(CommunityCommentRemovedEvent event) {
		notificationService.record(event.commentAuthorId(), event.moderatorId(),
				NotificationType.COMMUNITY_COMMENT_REMOVED, event.postId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onCommentRemoved(CommentRemovedEvent event) {
		notificationService.record(event.commentAuthorId(), event.moderatorId(), NotificationType.COMMENT_REMOVED,
				event.postId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onCommunityMemberRoleChanged(CommunityMemberRoleChangedEvent event) {
		NotificationType type = event.moderationGranted()
				? NotificationType.COMMUNITY_MODERATOR_GRANTED
				: NotificationType.COMMUNITY_MODERATOR_REVOKED;
		notificationService.record(event.userId(), event.changedBy(), type, event.communityId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onBanAppealSubmitted(CommunityBanAppealSubmittedEvent event) {
		communityMembership.moderatorIds(event.communityId())
				.forEach(moderatorId -> notificationService.record(moderatorId, event.userId(),
						NotificationType.BAN_APPEAL_SUBMITTED, event.communityId(), event.occurredAt()));
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onBanAppealAccepted(CommunityBanAppealAcceptedEvent event) {
		notificationService.record(event.userId(), event.moderatorId(), NotificationType.BAN_APPEAL_ACCEPTED,
				event.communityId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onBanEscalationAccepted(CommunityBanAppealEscalationAcceptedEvent event) {
		notificationService.record(event.userId(), event.adminId(), NotificationType.BAN_ESCALATION_ACCEPTED,
				event.communityId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onBanEscalationRejected(CommunityBanAppealEscalationRejectedEvent event) {
		notificationService.record(event.userId(), event.adminId(), NotificationType.BAN_ESCALATION_REJECTED,
				event.communityId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onBanAppealRejected(CommunityBanAppealRejectedEvent event) {
		notificationService.record(event.userId(), event.moderatorId(), NotificationType.BAN_APPEAL_REJECTED,
				event.communityId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPostReported(PostReportedEvent event) {
		if (event.communityId() == null) {
			adminDirectory.adminIds().forEach(adminId -> notificationService.record(adminId, event.reporterId(),
					NotificationType.POST_REPORTED, event.postId(), event.occurredAt()));
			return;
		}
		communityMembership.moderatorIds(event.communityId())
				.forEach(moderatorId -> notificationService.record(moderatorId, event.reporterId(),
						NotificationType.COMMUNITY_POST_REPORTED, event.postId(), event.occurredAt()));
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPostReportDismissed(PostReportDismissedEvent event) {
		notificationService.record(event.reporterId(), event.moderatorId(), NotificationType.POST_REPORT_DISMISSED,
				event.postId(), event.occurredAt());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onCommentReported(CommentReportedEvent event) {
		if (event.communityId() == null) {
			adminDirectory.adminIds().forEach(adminId -> notificationService.record(adminId, event.reporterId(),
					NotificationType.COMMENT_REPORTED, event.postId(), event.occurredAt()));
			return;
		}
		communityMembership.moderatorIds(event.communityId())
				.forEach(moderatorId -> notificationService.record(moderatorId, event.reporterId(),
						NotificationType.COMMUNITY_COMMENT_REPORTED, event.postId(), event.occurredAt()));
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onCommentReportDismissed(CommentReportDismissedEvent event) {
		notificationService.record(event.reporterId(), event.moderatorId(), NotificationType.COMMENT_REPORT_DISMISSED,
				event.postId(), event.occurredAt());
	}
}
