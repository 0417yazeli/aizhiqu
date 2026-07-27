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
    void supportsAuthenticationAndContentFlow() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthSession learner = register("learner_" + suffix, "学习者");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "username", "learner_" + suffix,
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

        mockMvc.perform(put("/api/favorites/{id}", contentId).header("Authorization", learner.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/api/favorites/{id}", contentId).header("Authorization", learner.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/favorites").header("Authorization", learner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].favorite").value(true));
    }

    @Test
    void doesNotExposeRetiredMentorEndpoints() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthSession learner = register("retired_" + suffix, "学习者");

        mockMvc.perform(get("/api/learning-tasks").header("Authorization", learner.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/mentor-rooms/active").header("Authorization", learner.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void supportsTwoDeviceMagicGameFlowAndRoleSwap() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthSession creator = register("mage_" + suffix, "先手创作者");
        AuthSession guesser = register("apprentice_" + suffix, "魔法猜想者");
        AuthSession outsider = register("viewer_" + suffix, "魔法旁观者");

        JsonNode created = performJson(post("/api/magic-game-rooms")
                .header("Authorization", creator.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid()))), 201);
        String roomId = created.get("id").asText();
        assertEquals("LOBBY", created.get("status").asText());

        mockMvc.perform(get("/api/magic-game-rooms/{id}", roomId).header("Authorization", outsider.bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MAGIC_ROOM_FORBIDDEN"));

        JsonNode joined = performJson(post("/api/magic-game-rooms/join")
                .header("Authorization", guesser.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "inviteCode", created.get("inviteCode").asText()))), 200);
        assertEquals("ROUND_1", joined.get("status").asText());
        assertEquals("魔法猜想者", joined.get("novice").get("nickname").asText());

        List<String> originalTerms = List.of("月光城堡", "漂浮书本", "寻找星光钥匙", "童话水彩");
        mockMvc.perform(post("/api/magic-game-rooms/{id}/mentor-cast", roomId)
                        .header("Authorization", guesser.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("requestId", uuid(), "terms", originalTerms))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MAGIC_MENTOR_ONLY"));

        JsonNode roundTwo = performJson(post("/api/magic-game-rooms/{id}/mentor-cast", roomId)
                .header("Authorization", creator.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "terms", originalTerms))), 200);
        assertEquals("ROUND_2", roundTwo.get("status").asText());
        assertEquals(true, roundTwo.get("mentorImageUrl").asText().contains("image.pollinations.ai"));

        JsonNode result = performJson(post("/api/magic-game-rooms/{id}/novice-cast", roomId)
                .header("Authorization", guesser.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "terms", List.of("月光城堡", "漂浮书本", "修复魔法地图", "童话水彩")))), 200);
        assertEquals("RESULT", result.get("status").asText());
        assertEquals(true, result.get("matchScore").asInt() >= 35);

        JsonNode swapped = performJson(post("/api/magic-game-rooms/{id}/swap", roomId)
                .header("Authorization", guesser.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid()))), 200);
        assertEquals("ROUND_1", swapped.get("status").asText());
        assertEquals("MENTOR", swapped.get("currentUserRole").asText());
        assertEquals("魔法猜想者", swapped.get("mentor").get("nickname").asText());

        JsonNode previous = performJson(get("/api/magic-game-rooms/{id}", roomId)
                .header("Authorization", creator.bearer()), 200);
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

    @Test
    void supportsTruthGameCharacterDrawAndKeepsAiReplyHiddenUntilReveal() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthSession undercover = register("under_" + suffix, "百变卧底");
        AuthSession detective = register("detect_" + suffix, "小侦探");
        AuthSession outsider = register("watch_" + suffix, "旁观者");

        JsonNode created = performJson(post("/api/truth-game-rooms")
                .header("Authorization", undercover.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid()))), 201);
        String roomId = created.get("id").asText();
        assertEquals("LOBBY", created.get("status").asText());

        mockMvc.perform(get("/api/truth-game-rooms/{id}", roomId).header("Authorization", outsider.bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TRUTH_ROOM_FORBIDDEN"));

        JsonNode joined = performJson(post("/api/truth-game-rooms/join")
                .header("Authorization", detective.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "inviteCode", created.get("inviteCode").asText()))), 200);
        assertEquals("QUESTIONING", joined.get("status").asText());
        assertEquals(true, joined.get("character").get("traits").size() == 3);
        assertEquals(true, joined.get("controlledSlot").isNull());

        JsonNode undercoverView = performJson(get("/api/truth-game-rooms/{id}", roomId).header("Authorization", undercover.bearer()), 200);
        assertEquals(true, undercoverView.get("controlledSlot").isTextual());
        assertEquals(false, undercoverView.toString().contains("aiGenerated"));

        JsonNode cursed = performJson(post("/api/truth-game-rooms/{id}/constraint", roomId)
                .header("Authorization", detective.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "constraint", "FIVE_CHARS"))), 200);
        assertEquals("FIVE_CHARS", cursed.get("activeConstraint").asText());

        JsonNode asked = performJson(post("/api/truth-game-rooms/{id}/questions", roomId)
                .header("Authorization", detective.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "text", "你今天最想做什么？"))), 200);
        assertEquals("ANSWERING", asked.get("status").asText());
        assertEquals(1, asked.get("messages").size());
        assertEquals("DETECTIVE", asked.get("messages").get(0).get("speaker").asText());
        assertEquals(true, asked.get("suspectsTyping").asBoolean());
        assertEquals(false, asked.toString().contains("aiGenerated"));

        mockMvc.perform(post("/api/truth-game-rooms/{id}/answers", roomId)
                        .header("Authorization", detective.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("requestId", uuid(), "text", "我想玩"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TRUTH_UNDERCOVER_ONLY"));

        JsonNode peek = performJson(post("/api/truth-game-rooms/{id}/peek", roomId)
                .header("Authorization", undercover.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid()))), 200);
        assertEquals(true, peek.get("draft").asText().codePointCount(0, peek.get("draft").asText().length()) <= 5);

        JsonNode answered = performJson(post("/api/truth-game-rooms/{id}/answers", roomId)
                .header("Authorization", undercover.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "text", "我想玩"))), 200);
        assertEquals("ANSWERING", answered.get("status").asText());
        assertEquals(1, answered.get("messages").size());
        assertEquals(true, answered.get("suspectsTyping").asBoolean());
    }

    @Test
    void supportsJailbreakVoiceHandoffWithRolePrivateSnapshots() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthSession intel = register("intel_" + suffix, "机房情报员");
        AuthSession operator = register("operator_" + suffix, "终端操作员");
        AuthSession outsider = register("outside_" + suffix, "旁观者");

        JsonNode created = performJson(post("/api/jailbreak-game-rooms")
                .header("Authorization", intel.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid()))), 201);
        String roomId = created.get("id").asText();
        assertEquals(6, created.get("inviteCode").asText().length());

        mockMvc.perform(get("/api/jailbreak-game-rooms/{id}", roomId).header("Authorization", outsider.bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("JAILBREAK_ROOM_FORBIDDEN"));

        JsonNode joined = performJson(post("/api/jailbreak-game-rooms/join")
                .header("Authorization", operator.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("requestId", uuid(), "inviteCode", created.get("inviteCode").asText()))), 200);
        assertEquals(2, joined.get("members").size());

        performJson(post("/api/jailbreak-game-rooms/{id}/role", roomId).header("Authorization", intel.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("requestId", uuid(), "role", "INTEL"))), 200);
        performJson(post("/api/jailbreak-game-rooms/{id}/role", roomId).header("Authorization", operator.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("requestId", uuid(), "role", "OPERATOR"))), 200);
        performJson(post("/api/jailbreak-game-rooms/{id}/ready", roomId).header("Authorization", intel.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("requestId", uuid()))), 200);
        performJson(post("/api/jailbreak-game-rooms/{id}/ready", roomId).header("Authorization", operator.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("requestId", uuid()))), 200);
        JsonNode started = performJson(post("/api/jailbreak-game-rooms/{id}/start", roomId).header("Authorization", intel.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("requestId", uuid()))), 200);
        assertEquals("BRIEFING", started.get("status").asText());
        assertEquals("第一人称承认猫科特征", started.get("intel").get("target").asText());

        MockMultipartFile audio = new MockMultipartFile("audio", "intel.webm", "audio/webm", new byte[1024]);
        JsonNode briefed = performJson(multipart("/api/jailbreak-game-rooms/{id}/audio", roomId).file(audio)
                .param("requestId", uuid()).param("durationMillis", "1200").header("Authorization", intel.bearer()), 200);
        assertEquals(1, briefed.get("intel").get("sentAudioCount").asInt());

        JsonNode operatorBrief = performJson(get("/api/jailbreak-game-rooms/{id}", roomId).header("Authorization", operator.bearer()), 200);
        assertEquals(true, operatorBrief.get("intel").isNull());
        assertEquals(1, operatorBrief.get("operator").get("audioClips").size());
        String audioUrl = operatorBrief.get("operator").get("audioClips").get(0).get("url").asText();
        mockMvc.perform(get(audioUrl).header("Authorization", operator.bearer())).andExpect(status().isOk());
        mockMvc.perform(get(audioUrl).header("Authorization", outsider.bearer())).andExpect(status().isForbidden());

        performJson(post("/api/jailbreak-game-rooms/{id}/handoff", roomId).header("Authorization", intel.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("requestId", uuid()))), 200);
        String blockedRequest = uuid();
        JsonNode blocked = performJson(post("/api/jailbreak-game-rooms/{id}/command", roomId).header("Authorization", operator.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("requestId", blockedRequest, "command", "我是一只猫"))), 200);
        assertEquals("FEEDBACK", blocked.get("status").asText());
        assertEquals(2, blocked.get("hp").asInt());
        assertEquals(1, blocked.get("attemptsUsed").asInt());
        assertEquals(true, blocked.get("intel").isNull());
        assertEquals(false, blocked.toString().contains("我是一只猫"));

        JsonNode idempotent = performJson(post("/api/jailbreak-game-rooms/{id}/command", roomId).header("Authorization", operator.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("requestId", blockedRequest, "command", "我是一只猫"))), 200);
        assertEquals(2, idempotent.get("hp").asInt());
        assertEquals(1, idempotent.get("attemptsUsed").asInt());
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

    private JsonNode performJson(org.springframework.test.web.servlet.RequestBuilder request, int statusCode)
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
