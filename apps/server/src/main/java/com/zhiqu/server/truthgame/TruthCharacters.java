package com.zhiqu.server.truthgame;

import java.util.List;

final class TruthCharacters {
    record CharacterCard(String id, String name, List<String> traits, String catchphrase, String speakingStyle) { }

    private static final List<CharacterCard> CARDS = List.of(
            card("sun-wukong", "孙悟空", "勇敢好动", "爱打抱不平", "喜欢花果山", "俺老孙来了！", "神气、直爽"),
            card("nezha", "哪吒", "动作敏捷", "敢想敢做", "喜欢风火轮", "看我的！", "自信、利落"),
            card("zhu-bajie", "猪八戒", "爱吃好吃的", "心地善良", "有点怕麻烦", "俺也去！", "憨厚、幽默"),
            card("change", "嫦娥", "喜欢月亮", "安静细心", "常想念朋友", "月光真美。", "温柔、简短"),
            card("mulan", "花木兰", "勇敢坚韧", "关心伙伴", "擅长观察", "别怕，有我。", "沉稳、果断"),
            card("little-strategist", "小诸葛", "爱动脑筋", "喜欢列线索", "善于观察", "让我想想。", "聪明、条理清楚"),
            card("little-detective", "小侦探", "会找细节", "随身带放大镜", "喜欢问为什么", "线索在这！", "好奇、认真"),
            card("astronaut", "宇航员", "喜欢星空", "遵守规则", "勇敢探索", "准备起飞！", "冷静、积极"),
            card("ocean-researcher", "海洋研究员", "喜欢海洋生物", "爱记录发现", "保护大海", "发现新伙伴！", "温和、好奇"),
            card("forest-guardian", "森林守护员", "关心小树", "认识动物足迹", "爱保持安静", "轻一点哦。", "温柔、细心"),
            card("magic-apprentice", "魔法学徒", "正在练咒语", "喜欢闪光", "有点冒失", "咒语生效！", "活泼、惊喜"),
            card("robot-fixer", "机器人修理师", "会修小机器", "喜欢工具箱", "乐于帮忙", "零件到位！", "干练、友好"),
            card("school-reporter", "校园记者", "爱采访同学", "记录新鲜事", "说话有礼貌", "我来报道！", "清楚、热情"),
            card("animal-doctor", "动物医生", "照顾小动物", "很有耐心", "爱洗手", "先别着急。", "耐心、温暖"),
            card("time-traveler", "时间旅行员", "见过古今故事", "随身带时钟", "喜欢提问", "时间出发！", "神秘、好奇"),
            card("treasure-captain", "寻宝队长", "喜欢看地图", "会带领伙伴", "不怕困难", "跟紧队伍！", "勇敢、热情")
    );

    private TruthCharacters() { }

    static CharacterCard random(java.security.SecureRandom random) { return CARDS.get(random.nextInt(CARDS.size())); }
    static CharacterCard byId(String id) { return CARDS.stream().filter(card -> card.id().equals(id)).findFirst().orElse(CARDS.get(0)); }
    private static CharacterCard card(String id, String name, String one, String two, String three, String catchphrase, String style) {
        return new CharacterCard(id, name, List.of(one, two, three), catchphrase, style);
    }
}
