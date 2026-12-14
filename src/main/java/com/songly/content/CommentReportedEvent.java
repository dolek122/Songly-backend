package com.songly.content;

import java.time.Instant;
import java.util.UUID;

public record CommentReportedEvent(UUID communityId, UUID postId, UUID commentId, UUID reporterId, Instant occurredAt) {
}
