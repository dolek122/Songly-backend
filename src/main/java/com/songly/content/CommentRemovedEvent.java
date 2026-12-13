package com.songly.content;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record CommentRemovedEvent(UUID postId, UUID commentId, UUID commentAuthorId, UUID moderatorId,
		Set<UUID> reporterIds, Instant occurredAt) {
}
