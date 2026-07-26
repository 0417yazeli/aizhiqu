package com.zhiqu.server;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApiFlowIntegrationTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void supportsAuthenticationContentAndTwoDeviceMentorFlow() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthSession mentor = register("mentor_" + suffix, "引导者");
        AuthSession novice = register("novice_" + suffix, "探索者");
        AuthSession outsider = register("other_" + suffix, "旁观者");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "username", "mentor_" + suffix,
                                "password", "StudyPass123",
                                "nickname", "重复账号"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));

        String contentId = objectMapper.readTree(mockMvc.perform(get("/api/contents"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$[0].title").isNotEmpty())
                        .andReturn().getResponse().getContentAsString())
                .get(0).get("id").asText();

        mockMvc.perform(put("/api/favorites/{id}", contentId).header("Authorization", mentor.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/api/favorites/{id}", contentId).header("Authorization", mentor.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/favorites").header("Authorization", mentor.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].favorite").value(true));

        JsonNode tasks = objectMapper.readTree(mockMvc.perform(get("/api/learning-tasks")
                        .header("Authorization", mentor.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].items.roles.length()").value(6))
                .andReturn().getResponse().getContentAsString());
        String taskId = tasks.get(0).get("id").asText();

        JsonNode created = performJson(post("/api/mentor-rooms")
                        .header("Authorization", mentor.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("requestId", uuid(), "taskId", taskId))), 201);
        String roomId = created.get("id").asText();
        String inviteCode = created.get("inviteCode").asText();

        mockMvc.perform(get("/api/mentor-rooms/{id}", roomId).header("Authorization", outsider.bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ROOM_FORBIDDEN"));

        JsonNode joined = performJson(post("/api/mentor-rooms/join")
                        .header("Authorization", novice.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("requestId", uuid(), "inviteCode", inviteCode))), 200);
        assertEquals("NOVICE_WORKING", joined.get("status").asText());
        assertEquals("探索者", joined.get("novice").get("nickname").asText());

        String submissionRequestId = uuid();
        Map<String, Object> submission = Map.of(
                "requestId", submissionRequestId,
                "roleItem", "耐心的小学科学老师",
                "sceneItem", "帮助我理解一次没听懂的课堂知识",
                "toneItem", "使用简单、鼓励的语气",
                "requirementItem", "使用三个要点回答",
                "promptText", "请作为老师，用三个要点帮助我理解机器学习。"
        );
        mockMvc.perform(post("/api/mentor-rooms/{id}/submission", roomId)
                        .header("Authorization", mentor.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(submission)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOVICE_ONLY"));

        performJson(post("/api/mentor-rooms/{id}/submission", roomId)
                .header("Authorization", novice.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(submission)), 200);
        mockMvc.perform(post("/api/mentor-rooms/{id}/submission", roomId)
                        .header("Authorization", novice.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(submission)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_FOR_MENTOR"));

        performJson(post("/api/mentor-rooms/{id}/review", roomId)
                .header("Authorization", mentor.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "requestId", uuid(),
                        "goalChecked", true,
                        "contextChecked", true,
                        "formatChecked", true,
                        "constraintChecked", false,
                        "suggestion", "补充适合的年龄和一个生活例子，结果会更容易理解。",
                        "optimizedPrompt", "请作为耐心的小学科学老师，面向8岁学生，用三个要点和一个生活例子解释机器学习。"
                ))), 200);

        JsonNode completed = performJson(post("/api/mentor-rooms/{id}/confirm", roomId)
                .header("Authorization", novice.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid()))), 200);
        assertEquals("COMPLETED", completed.get("status").asText());
        assertEquals("PROMPT_PARTNERS", completed.get("badgeCode").asText());

        mockMvc.perform(get("/api/mentor-rooms/{id}", roomId).header("Authorization", mentor.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.submission.promptText").value("请作为老师，用三个要点帮助我理解机器学习。"))
                .andExpect(jsonPath("$.review.optimizedPrompt").isNotEmpty());
    }

    @Test
    void supportsTwoDeviceMagicGameFlowAndRoleSwap() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthSession mentor = register("mage_" + suffix, "魔法老手");
        AuthSession novice = register("apprentice_" + suffix, "魔法新手");
        AuthSession outsider = register("viewer_" + suffix, "魔法旁观者");

        JsonNode created = performJson(post("/api/magic-game-rooms")
                .header("Authorization", mentor.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid()))), 201);
        String roomId = created.get("id").asText();
        assertEquals("LOBBY", created.get("status").asText());

        mockMvc.perform(get("/api/magic-game-rooms/{id}", roomId).header("Authorization", outsider.bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MAGIC_ROOM_FORBIDDEN"));

        JsonNode joined = performJson(post("/api/magic-game-rooms/join")
                .header("Authorization", novice.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "inviteCode", created.get("inviteCode").asText()))), 200);
        assertEquals("ROUND_1", joined.get("status").asText());
        assertEquals("魔法新手", joined.get("novice").get("nickname").asText());

        List<String> originalTerms = List.of("月光城堡", "漂浮书本", "寻找星光钥匙", "童话水彩");
        mockMvc.perform(post("/api/magic-game-rooms/{id}/mentor-cast", roomId)
                        .header("Authorization", novice.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("requestId", uuid(), "terms", originalTerms))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MAGIC_MENTOR_ONLY"));

        JsonNode roundTwo = performJson(post("/api/magic-game-rooms/{id}/mentor-cast", roomId)
                .header("Authorization", mentor.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "terms", originalTerms))), 200);
        assertEquals("ROUND_2", roundTwo.get("status").asText());
        assertEquals(true, roundTwo.get("mentorImageUrl").asText().contains("image.pollinations.ai"));

        JsonNode result = performJson(post("/api/magic-game-rooms/{id}/novice-cast", roomId)
                .header("Authorization", novice.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "terms", List.of("月光城堡", "漂浮书本", "修复魔法地图", "童话水彩")))), 200);
        assertEquals("RESULT", result.get("status").asText());
        assertEquals(true, result.get("matchScore").asInt() >= 35);

        JsonNode swapped = performJson(post("/api/magic-game-rooms/{id}/swap", roomId)
                .header("Authorization", novice.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid()))), 200);
        assertEquals("ROUND_1", swapped.get("status").asText());
        assertEquals("MENTOR", swapped.get("currentUserRole").asText());
        assertEquals("魔法新手", swapped.get("mentor").get("nickname").asText());

        JsonNode previous = performJson(get("/api/magic-game-rooms/{id}", roomId)
                .header("Authorization", mentor.bearer()), 200);
        assertEquals(swapped.get("id").asText(), previous.get("nextRoomId").asText());
    }

    @Test
    void supportsBlindBoxDiscoveryAndVoiceHandoffWithoutLeakingHiddenDetails() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthSession boss = register("boss_" + suffix, "盲盒老板");
        AuthSession designer = register("designer_" + suffix, "盲盒设计师");
        AuthSession outsider = register("observer_" + suffix, "盲盒旁观者");

        JsonNode created = performJson(post("/api/blind-box-rooms")
                .header("Authorization", boss.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "taskMode", "SEED"))), 201);
        String roomId = created.get("id").asText();
        assertEquals("LOBBY", created.get("status").asText());

        mockMvc.perform(get("/api/blind-box-rooms/{id}", roomId).header("Authorization", outsider.bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("BLIND_BOX_ROOM_FORBIDDEN"));

        JsonNode joined = performJson(post("/api/blind-box-rooms/join")
                .header("Authorization", designer.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "inviteCode", created.get("inviteCode").asText()))), 200);
        assertEquals("DISCOVERY", joined.get("status").asText());
        assertEquals(true, joined.get("task").isNull());
        assertEquals(true, joined.get("realRequirements").isNull());

        JsonNode asked = performJson(post("/api/blind-box-rooms/{id}/questions", roomId)
                .header("Authorization", boss.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "questionIndex", 0))), 200);
        assertEquals(1, asked.get("discoveryHistory").size());

        performJson(post("/api/blind-box-rooms/{id}/finish-discovery", roomId)
                .header("Authorization", boss.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid()))), 200);

        MockMultipartFile audio = new MockMultipartFile("audio", "brief.webm", "audio/webm", new byte[1024]);
        String audioBody = mockMvc.perform(multipart("/api/blind-box-rooms/{id}/audio", roomId)
                        .file(audio).param("requestId", uuid()).header("Authorization", boss.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PROMPT_WRITING"))
                .andReturn().getResponse().getContentAsString();
        String audioUrl = objectMapper.readTree(audioBody).get("audioUrl").asText();
        assertEquals(true, audioUrl.contains("/media/"));
        mockMvc.perform(get(audioUrl).header("Authorization", designer.bearer()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentTypeCompatibleWith(MediaType.valueOf("audio/webm")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(new byte[1024]));
    }

    private AuthSession register(String username, String nickname) throws Exception {
        JsonNode response = performJson(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "username", username,
                        "password", "StudyPass123",
                        "nickname", nickname
                ))), 201);
        return new AuthSession(response.get("accessToken").asText(), response.get("refreshToken").asText());
    }

    private JsonNode performJson(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, int statusCode)
            throws Exception {
        String body = mockMvc.perform(request)
                .andExpect(status().is(statusCode))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private String uuid() {
        return UUID.randomUUID().toString();
    }

    private record AuthSession(String accessToken, String refreshToken) {
        String bearer() { return "Bearer " + accessToken; }
    }
}
