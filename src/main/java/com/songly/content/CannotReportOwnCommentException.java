package com.songly.content;

import com.songly.common.web.ApiException;
import org.springframework.http.HttpStatus;

class CannotReportOwnCommentException extends ApiException {

	CannotReportOwnCommentException() {
		super(HttpStatus.BAD_REQUEST, "CANNOT_REPORT_OWN_COMMENT", "Nie można zgłosić własnego komentarza");
	}
}
