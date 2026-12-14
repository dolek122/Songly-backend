package com.songly.content;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record CommunityCommentRemovedEvent(UUID communityId, UUID postId, UUID commentAuthorId, UUID moderatorId,
		Set<UUID> reporterIds, Instant occurredAt) {
}
