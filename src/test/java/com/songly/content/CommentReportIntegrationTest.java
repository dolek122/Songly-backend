package com.songly.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.songly.AbstractIntegrationTest;
import com.songly.RecordingMailSenderConfig.SentMail;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@TestPropertySource(properties = "songly.security.rate-limit.enabled=false")
class CommentReportIntegrationTest extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private StringRedisTemplate redisTemplate;

	private record TestUser(String token, String userId, String email) {
	}

	private record CommentThread(String communityId, String postId, String commentId) {
	}

	private TestUser user(String prefix) throws Exception {
		String email = prefix + "-" + UUID.randomUUID() + "@comment-report.test";
		String token = json(registerAndVerify(email, "password123").getResponse().getContentAsString())
				.get("accessToken").asText();
		String userId = json(mockMvc.perform(get("/api/v1/profiles/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("userId").asText();
		return new TestUser(token, userId, email);
	}

	private TestUser admin(String prefix) throws Exception {
		TestUser user = user(prefix);
		jdbcTemplate.update("UPDATE users SET is_admin = TRUE WHERE id = ?", UUID.fromString(user.userId()));
		return user;
	}

	private JsonNode json(String body) {
		return objectMapper.readTree(body);
	}

	private String createPost(TestUser author, String content) throws Exception {
		return json(mockMvc
				.perform(post("/api/v1/posts").header("Authorization", "Bearer " + author.token())
						.contentType(MediaType.APPLICATION_JSON).content("""
								{"content":"%s"}""".formatted(content)))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
	}

	private String comment(TestUser author, String postId, String content) throws Exception {
		return json(mockMvc
				.perform(post("/api/v1/posts/" + postId + "/comments")
						.header("Authorization", "Bearer " + author.token()).contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"content":"%s"}""".formatted(content)))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
	}

	private CommentThread regularThread(TestUser postAuthor, TestUser commenter, String content) throws Exception {
		String postId = createPost(postAuthor, "post z komentarzami");
		return new CommentThread(null, postId, comment(commenter, postId, content));
	}

	private CommentThread communityThread(TestUser owner, TestUser commenter, String content) throws Exception {
		String communityId = json(mockMvc
				.perform(post("/api/v1/communities").header("Authorization", "Bearer " + owner.token())
						.contentType(MediaType.APPLICATION_JSON).content("""
								{"name":"%s","description":"opis"}""".formatted("Kom " + UUID.randomUUID())))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
		String postId = json(mockMvc
				.perform(post("/api/v1/communities/" + communityId + "/posts")
						.header("Authorization", "Bearer " + owner.token()).contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"content":"post w spolecznosci"}"""))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
		return new CommentThread(communityId, postId, comment(commenter, postId, content));
	}

	private int reportComment(TestUser reporter, String postId, String commentId) throws Exception {
		return mockMvc
				.perform(post("/api/v1/posts/" + postId + "/comments/" + commentId + "/reports")
						.header("Authorization", "Bearer " + reporter.token()).contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"reason":"HARASSMENT","details":"obrazliwy"}"""))
				.andReturn().getResponse().getStatus();
	}

	private int reportPost(TestUser reporter, String postId) throws Exception {
		return mockMvc.perform(
				post("/api/v1/posts/" + postId + "/reports").header("Authorization", "Bearer " + reporter.token())
						.contentType(MediaType.APPLICATION_JSON).content("""
								{"reason":"SPAM"}"""))
				.andReturn().getResponse().getStatus();
	}

	private List<JsonNode> queue(String path, TestUser viewer, String postId) throws Exception {
		JsonNode content = json(
				mockMvc.perform(get(path + "?size=100").header("Authorization", "Bearer " + viewer.token()))
						.andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
				.get("content");
		List<JsonNode> entries = new ArrayList<>();
		for (JsonNode entry : content) {
			if (postId.equals(entry.get("post").get("id").asText())) {
				entries.add(entry);
			}
		}
		return entries;
	}

	private List<JsonNode> adminQueue(TestUser adminUser, String postId) throws Exception {
		return queue("/api/v1/admin/post-reports", adminUser, postId);
	}

	private JsonNode commentEntry(List<JsonNode> entries, String commentId) {
		return entries.stream().filter(entry -> !entry.get("comment").isNull())
				.filter(entry -> commentId.equals(entry.get("comment").get("id").asText())).findFirst().orElseThrow();
	}

	private int removeAsAdmin(TestUser requester, String commentId) throws Exception {
		return mockMvc.perform(
				delete("/api/v1/admin/comments/" + commentId).header("Authorization", "Bearer " + requester.token()))
				.andReturn().getResponse().getStatus();
	}

	private List<JsonNode> notificationsOfType(TestUser user, String type) throws Exception {
		JsonNode content = json(
				mockMvc.perform(get("/api/v1/notifications").header("Authorization", "Bearer " + user.token()))
						.andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
				.get("content");
		List<JsonNode> matching = new ArrayList<>();
		for (JsonNode node : content) {
			if (type.equals(node.get("type").asText())) {
				matching.add(node);
			}
		}
		return matching;
	}

	private List<String> platformLogActions(TestUser adminUser, TestUser subject) throws Exception {
		JsonNode content = json(mockMvc
				.perform(get("/api/v1/admin/moderation-log?userId=" + subject.userId()).header("Authorization",
						"Bearer " + adminUser.token()))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("content");
		List<String> actions = new ArrayList<>();
		content.forEach(entry -> actions.add(entry.get("action").asText()));
		return actions;
	}

	private long decisions(TestUser user, String outcome) {
		return jdbcTemplate.queryForObject("select count(*) from reporter_decisions where user_id = ? and outcome = ?",
				Long.class, UUID.fromString(user.userId()), outcome);
	}

	private int commentCount(String postId) {
		return jdbcTemplate.queryForObject("select count(*) from comments where post_id = ?", Integer.class,
				UUID.fromString(postId));
	}

	@Test
	void reportingRules_ownCommentDuplicatesAndWrongPost() throws Exception {
		TestUser postAuthor = user("rules-post");
		TestUser commenter = user("rules-commenter");
		TestUser reporter = user("rules-reporter");
		CommentThread thread = regularThread(postAuthor, commenter, "komentarz");
		String otherPost = createPost(postAuthor, "inny post");

		mockMvc.perform(post("/api/v1/posts/" + thread.postId() + "/comments/" + thread.commentId() + "/reports")
				.header("Authorization", "Bearer " + commenter.token()).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"reason":"SPAM"}""")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("CANNOT_REPORT_OWN_COMMENT"));
		assertThat(reportComment(reporter, thread.postId(), thread.commentId())).isEqualTo(202);
		mockMvc.perform(post("/api/v1/posts/" + thread.postId() + "/comments/" + thread.commentId() + "/reports")
				.header("Authorization", "Bearer " + reporter.token()).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"reason":"SPAM"}""")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("COMMENT_ALREADY_REPORTED"));
		assertThat(reportPost(reporter, thread.postId())).isEqualTo(202);
		assertThat(reportComment(reporter, otherPost, thread.commentId())).isEqualTo(404);
		assertThat(reportComment(reporter, thread.postId(), UUID.randomUUID().toString())).isEqualTo(404);
		assertThat(jdbcTemplate.queryForObject("select count(*) from post_reports where reporter_id = ?", Long.class,
				UUID.fromString(reporter.userId()))).isEqualTo(2);
	}

	@Test
	void commentsOfBlockedUsersCannotBeReported() throws Exception {
		TestUser postAuthor = user("block-post");
		TestUser commenter = user("block-commenter");
		TestUser reporter = user("block-reporter");
		CommentThread thread = regularThread(postAuthor, commenter, "komentarz");
		mockMvc.perform(
				put("/api/v1/blocks/" + reporter.userId()).header("Authorization", "Bearer " + commenter.token()))
				.andExpect(status().isNoContent());

		assertThat(reportComment(reporter, thread.postId(), thread.commentId())).isEqualTo(404);
	}

	@Test
	void regularComments_goToAdmins_onceWhilePending() throws Exception {
		TestUser adminUser = admin("notify-admin");
		TestUser postAuthor = user("notify-post");
		TestUser commenter = user("notify-commenter");
		TestUser first = user("notify-first");
		TestUser second = user("notify-second");
		CommentThread thread = regularThread(postAuthor, commenter, "hejt");
		redisTemplate.delete("moderation-mail:report:platform");
		mails.clearFor(adminUser.email());

		assertThat(reportComment(first, thread.postId(), thread.commentId())).isEqualTo(202);
		assertThat(reportComment(second, thread.postId(), thread.commentId())).isEqualTo(202);

		List<JsonNode> notifications = notificationsOfType(adminUser, "COMMENT_REPORTED");
		assertThat(notifications).hasSize(1);
		assertThat(notifications.get(0).get("resourceId").asText()).isEqualTo(thread.postId());
		assertThat(notificationsOfType(adminUser, "POST_REPORTED")).isEmpty();
		assertThat(mails.sentTo(adminUser.email())).extracting(SentMail::subject)
				.containsExactly("Songly — nowe zgłoszenie komentarza");
	}

	@Test
	void adminQueue_showsTheCommentAndCountsReportsPerTarget() throws Exception {
		TestUser adminUser = admin("queue-admin");
		TestUser postAuthor = user("queue-post");
		TestUser commenter = user("queue-commenter");
		TestUser first = user("queue-first");
		TestUser second = user("queue-second");
		CommentThread thread = regularThread(postAuthor, commenter, "zgloszony komentarz");
		reportComment(first, thread.postId(), thread.commentId());
		reportComment(second, thread.postId(), thread.commentId());
		reportPost(first, thread.postId());

		List<JsonNode> entries = adminQueue(adminUser, thread.postId());
		assertThat(entries).hasSize(3);
		JsonNode commentReport = commentEntry(entries, thread.commentId());
		assertThat(commentReport.get("reason").asText()).isEqualTo("HARASSMENT");
		assertThat(commentReport.get("details").asText()).isEqualTo("obrazliwy");
		assertThat(commentReport.get("reportCount").asLong()).isEqualTo(2);
		assertThat(commentReport.get("comment").get("content").asText()).isEqualTo("zgloszony komentarz");
		assertThat(commentReport.get("comment").get("authorId").asText()).isEqualTo(commenter.userId());
		assertThat(commentReport.get("comment").get("postId").asText()).isEqualTo(thread.postId());
		assertThat(commentReport.get("post").get("content").asText()).isEqualTo("post z komentarzami");
		JsonNode postReport = entries.stream().filter(entry -> entry.get("comment").isNull()).findFirst().orElseThrow();
		assertThat(postReport.get("reportCount").asLong()).isEqualTo(1);
	}

	@Test
	void dismissingACommentReport_keepsTheComment() throws Exception {
		TestUser adminUser = admin("dismiss-admin");
		TestUser postAuthor = user("dismiss-post");
		TestUser commenter = user("dismiss-commenter");
		TestUser reporter = user("dismiss-reporter");
		CommentThread thread = regularThread(postAuthor, commenter, "w porzadku");
		reportComment(reporter, thread.postId(), thread.commentId());
		String reportId = commentEntry(adminQueue(adminUser, thread.postId()), thread.commentId()).get("id").asText();

		mockMvc.perform(post("/api/v1/admin/post-reports/" + reportId + "/dismissal").header("Authorization",
				"Bearer " + adminUser.token())).andExpect(status().isNoContent());

		assertThat(adminQueue(adminUser, thread.postId())).isEmpty();
		assertThat(commentCount(thread.postId())).isEqualTo(1);
		List<JsonNode> dismissed = notificationsOfType(reporter, "COMMENT_REPORT_DISMISSED");
		assertThat(dismissed).hasSize(1);
		assertThat(dismissed.get(0).get("resourceId").asText()).isEqualTo(thread.postId());
		assertThat(dismissed.get(0).get("actorDisplayName").isNull()).isTrue();
		assertThat(notificationsOfType(reporter, "POST_REPORT_DISMISSED")).isEmpty();
		assertThat(mails.lastTo(reporter.email()).body()).contains("zgłoszony przez Ciebie komentarz");
		assertThat(decisions(reporter, "DISMISSED")).isEqualTo(1);
		assertThat(platformLogActions(adminUser, reporter)).containsExactly("COMMENT_REPORT_DISMISSED");
	}

	@Test
	void adminRemovesAComment_upholdingOnlyItsReports() throws Exception {
		TestUser adminUser = admin("remove-admin");
		TestUser postAuthor = user("remove-post");
		TestUser commenter = user("remove-commenter");
		TestUser first = user("remove-first");
		TestUser second = user("remove-second");
		TestUser postReporter = user("remove-post-reporter");
		CommentThread thread = regularThread(postAuthor, commenter, "obelga");
		reportComment(first, thread.postId(), thread.commentId());
		reportComment(second, thread.postId(), thread.commentId());
		reportPost(postReporter, thread.postId());

		assertThat(removeAsAdmin(first, thread.commentId())).isEqualTo(403);
		assertThat(removeAsAdmin(adminUser, thread.commentId())).isEqualTo(204);
		assertThat(removeAsAdmin(adminUser, thread.commentId())).isEqualTo(404);

		assertThat(commentCount(thread.postId())).isZero();
		List<JsonNode> remaining = adminQueue(adminUser, thread.postId());
		assertThat(remaining).singleElement().satisfies(entry -> assertThat(entry.get("comment").isNull()).isTrue());
		List<JsonNode> removed = notificationsOfType(commenter, "COMMENT_REMOVED");
		assertThat(removed).hasSize(1);
		assertThat(removed.get(0).get("resourceId").asText()).isEqualTo(thread.postId());
		assertThat(removed.get(0).get("actorDisplayName").isNull()).isTrue();
		assertThat(mails.lastTo(commenter.email()).subject()).isEqualTo("Songly — Twój komentarz został usunięty");
		assertThat(platformLogActions(adminUser, commenter)).containsExactly("COMMENT_REMOVED");
		assertThat(platformLogActions(adminUser, first)).containsExactly("COMMENT_REPORT_UPHELD");
		assertThat(decisions(first, "UPHELD")).isEqualTo(1);
		assertThat(decisions(second, "UPHELD")).isEqualTo(1);
		assertThat(decisions(postReporter, "UPHELD")).isZero();
	}

	@Test
	void removingThePost_upholdsPostReportsButNotCommentReports() throws Exception {
		TestUser adminUser = admin("cascade-admin");
		TestUser postAuthor = user("cascade-post");
		TestUser commenter = user("cascade-commenter");
		TestUser commentReporter = user("cascade-comment-reporter");
		TestUser postReporter = user("cascade-post-reporter");
		CommentThread thread = regularThread(postAuthor, commenter, "komentarz");
		reportComment(commentReporter, thread.postId(), thread.commentId());
		reportPost(postReporter, thread.postId());

		mockMvc.perform(
				delete("/api/v1/admin/posts/" + thread.postId()).header("Authorization", "Bearer " + adminUser.token()))
				.andExpect(status().isNoContent());

		assertThat(decisions(postReporter, "UPHELD")).isEqualTo(1);
		assertThat(decisions(commentReporter, "UPHELD")).isZero();
		assertThat(jdbcTemplate.queryForObject("select count(*) from post_reports where post_id = ?", Long.class,
				UUID.fromString(thread.postId()))).isZero();
	}

	@Test
	void authorDeletingTheComment_closesReportsWithoutADecision() throws Exception {
		TestUser adminUser = admin("self-admin");
		TestUser postAuthor = user("self-post");
		TestUser commenter = user("self-commenter");
		TestUser reporter = user("self-reporter");
		CommentThread thread = regularThread(postAuthor, commenter, "pozaluje tego");
		reportComment(reporter, thread.postId(), thread.commentId());

		mockMvc.perform(delete("/api/v1/posts/" + thread.postId() + "/comments/" + thread.commentId())
				.header("Authorization", "Bearer " + commenter.token())).andExpect(status().isNoContent());

		assertThat(adminQueue(adminUser, thread.postId())).isEmpty();
		assertThat(decisions(reporter, "UPHELD")).isZero();
		assertThat(notificationsOfType(commenter, "COMMENT_REMOVED")).isEmpty();
	}

	@Test
	void communityComments_goToTheCommunityModerators() throws Exception {
		TestUser adminUser = admin("community-admin");
		TestUser owner = user("community-owner");
		TestUser commenter = user("community-commenter");
		TestUser reporter = user("community-reporter");
		CommentThread thread = communityThread(owner, commenter, "hejt w spolecznosci");

		assertThat(reportComment(reporter, thread.postId(), thread.commentId())).isEqualTo(202);

		assertThat(notificationsOfType(owner, "COMMUNITY_COMMENT_REPORTED")).singleElement()
				.satisfies(node -> assertThat(node.get("resourceId").asText()).isEqualTo(thread.postId()));
		assertThat(notificationsOfType(adminUser, "COMMENT_REPORTED")).isEmpty();
		assertThat(adminQueue(adminUser, thread.postId())).isEmpty();
		String communityQueue = "/api/v1/communities/" + thread.communityId() + "/post-reports";
		JsonNode entry = commentEntry(queue(communityQueue, owner, thread.postId()), thread.commentId());
		assertThat(entry.get("comment").get("content").asText()).isEqualTo("hejt w spolecznosci");

		mockMvc.perform(delete("/api/v1/admin/comments/" + thread.commentId()).header("Authorization",
				"Bearer " + adminUser.token())).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("COMMENT_IN_COMMUNITY"));
		assertThat(commentCount(thread.postId())).isEqualTo(1);

		mockMvc.perform(delete("/api/v1/posts/" + thread.postId() + "/comments/" + thread.commentId())
				.header("Authorization", "Bearer " + owner.token())).andExpect(status().isNoContent());

		assertThat(queue(communityQueue, owner, thread.postId())).isEmpty();
		assertThat(notificationsOfType(commenter, "COMMUNITY_COMMENT_REMOVED")).hasSize(1);
		assertThat(jdbcTemplate.queryForObject(
				"select count(*) from reporter_decisions where user_id = ? and outcome = 'UPHELD' and community_id = ?",
				Long.class, UUID.fromString(reporter.userId()), UUID.fromString(thread.communityId()))).isEqualTo(1);
		assertThat(jdbcTemplate.queryForList(
				"select action from moderation_log_entries where subject_id = ? and community_id = ?", String.class,
				UUID.fromString(reporter.userId()), UUID.fromString(thread.communityId())))
				.containsExactly("COMMENT_REPORT_UPHELD");
	}

	@Test
	void parallelRemovals_notifyTheAuthorOnce() throws Exception {
		TestUser firstAdmin = admin("race-admin1");
		TestUser secondAdmin = admin("race-admin2");
		TestUser postAuthor = user("race-post");
		TestUser commenter = user("race-commenter");
		TestUser reporter = user("race-reporter");
		CommentThread thread = regularThread(postAuthor, commenter, "do usuniecia");
		reportComment(reporter, thread.postId(), thread.commentId());

		ExecutorService pool = Executors.newFixedThreadPool(2);
		List<Integer> statuses = new ArrayList<>();
		try {
			CountDownLatch start = new CountDownLatch(1);
			List<Future<Integer>> futures = new ArrayList<>();
			for (TestUser adminUser : List.of(firstAdmin, secondAdmin)) {
				futures.add(pool.submit(() -> {
					start.await();
					return removeAsAdmin(adminUser, thread.commentId());
				}));
			}
			start.countDown();
			for (Future<Integer> future : futures) {
				statuses.add(future.get());
			}
		} finally {
			pool.shutdownNow();
		}

		assertThat(statuses).containsExactlyInAnyOrder(204, 404);
		assertThat(notificationsOfType(commenter, "COMMENT_REMOVED")).hasSize(1);
		assertThat(decisions(reporter, "UPHELD")).isEqualTo(1);
	}
}
