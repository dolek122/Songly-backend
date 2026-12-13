package com.songly.content;

import java.time.Instant;
import java.util.UUID;

public record CommentReportDismissedEvent(UUID communityId, UUID postId, UUID commentId, UUID reporterId,
		UUID moderatorId, Instant occurredAt) {
}
