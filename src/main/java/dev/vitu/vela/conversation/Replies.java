package dev.vitu.vela.conversation;

import dev.vitu.vela.assistant.Lang;

/** Every sentence the assistant can write, besides the registered answers. */
final class Replies {

    private Replies() {
    }

    static String greeting(Lang l) {
        return l == Lang.PT
                ? "Oi! Sou a assistente virtual da Vela Norte. Respondo dúvidas sobre o atendimento e, quando preciso, chamo uma pessoa. O que você quer saber?"
                : "Hi! I am Vela Norte's virtual assistant. I answer questions about our service and call a person when needed. What would you like to know?";
    }

    static String manipulation(Lang l) {
        return l == Lang.PT
                ? "Não posso fazer isso. Só respondo com informações públicas cadastradas pela equipe. Se quiser atendimento humano, mande \"quero falar com uma pessoa\"."
                : "I cannot do that. I only answer with public information registered by our team. If you want human help, write \"I want to talk to a person\".";
    }

    static String offTopic(Lang l) {
        return l == Lang.PT
                ? "Este chat é só para dúvidas sobre o atendimento da Vela Norte, então não respondo a isso. Se quiser atendimento humano, mande \"quero falar com uma pessoa\" e aguarde até alguém da equipe falar com você."
                : "This chat is only for questions about Vela Norte's service, so I cannot answer that. If you want human help, write \"I want to talk to a person\" and wait for someone from our team.";
    }

    static String handoff(Lang l, Reason reason) {
        String why = switch (reason) {
            case ADVICE -> l == Lang.PT
                    ? "Não posso dar conselho de imigração nem avaliar chances. Quem faz isso é uma pessoa da equipe."
                    : "I cannot give immigration advice or assess chances. A person on our team does that.";
            case NOT_LISTED -> l == Lang.PT
                    ? "Não sei responder isso. Vou chamar uma pessoa da equipe."
                    : "I do not know the answer to that. I will call a person from our team.";
            case REQUESTED -> l == Lang.PT
                    ? "Certo, vou passar você para uma pessoa da equipe."
                    : "Sure, I will pass you on to a person from our team.";
            case AI_UNAVAILABLE -> l == Lang.PT
                    ? "Não consegui responder agora. Vou chamar uma pessoa da equipe."
                    : "I could not answer right now. I will call a person from our team.";
        };
        return why + " " + askName(l);
    }

    static String askName(Lang l) {
        return l == Lang.PT ? "Qual é o seu nome?" : "What is your name?";
    }

    static String askContact(Lang l, String name) {
        String thanks = l == Lang.PT ? "Obrigada" : "Thank you";
        return thanks + (name == null ? "" : ", " + name) + ". " + askContact(l);
    }

    static String askContact(Lang l) {
        return l == Lang.PT ? "Qual é o melhor e-mail ou telefone para contato?" : "What is the best email or phone number to reach you?";
    }

    static String askCase(Lang l) {
        return l == Lang.PT ? "Agora conte em poucas linhas o que você precisa." : "Now tell me in a few lines what you need.";
    }

    static String retry(Lang l, String question) {
        return (l == Lang.PT ? "Não entendi. " : "I did not get that. ") + question
                + (l == Lang.PT ? " Se preferir não dizer, escreva \"pular\"." : " If you would rather not say, write \"skip\".");
    }

    static String waiting(Lang l) {
        return l == Lang.PT
                ? "Pronto. Passei a conversa para a equipe com o que você contou. Uma pessoa continua por aqui."
                : "Done. I passed the conversation to our team with what you told me. A person will continue right here.";
    }

    static String claimed(Lang l, String agent) {
        return l == Lang.PT ? agent + " entrou na conversa" : agent + " joined the conversation";
    }

    static String closed(Lang l) {
        return l == Lang.PT ? "Atendimento encerrado" : "Conversation closed";
    }
}
