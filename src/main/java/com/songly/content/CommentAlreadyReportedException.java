package com.songly.content;

import com.songly.common.web.ApiException;
import org.springframework.http.HttpStatus;

class CommentAlreadyReportedException extends ApiException {

	CommentAlreadyReportedException() {
		super(HttpStatus.CONFLICT, "COMMENT_ALREADY_REPORTED", "Ten komentarz został już przez Ciebie zgłoszony");
	}
}
