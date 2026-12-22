package dev.vitu.vela.assistant;

public record Faq(String id, Localized topic, Localized question, Localized answer) {

    public record Localized(String pt, String en) {

        public String in(Lang lang) {
            return lang == Lang.PT ? pt : en;
        }
    }
}
