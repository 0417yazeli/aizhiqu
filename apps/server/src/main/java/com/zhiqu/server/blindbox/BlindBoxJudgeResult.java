package com.zhiqu.server.blindbox;

import java.util.List;

record BlindBoxJudgeResult(int promptScore, int imageScore, int totalScore, String comment, List<String> matchedDetails, List<String> missingDetails) {}
