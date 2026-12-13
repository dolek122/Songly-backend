package com.songly.content;

import com.songly.common.web.ApiException;
import org.springframework.http.HttpStatus;

class CommentInCommunityException extends ApiException {

	CommentInCommunityException() {
		super(HttpStatus.CONFLICT, "COMMENT_IN_COMMUNITY",
				"Komentarz ze społeczności usuwa moderacja tej społeczności");
	}
}
