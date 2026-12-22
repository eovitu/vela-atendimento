package dev.vitu.vela.assistant;

import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

/**
 * Fixed rules that run before the model. They catch the obvious cases even when the model is wrong or offline.
 * Paraphrases are left to the model, which has the same restrictions. Patterns run on {@link Text#normalize}.
 */
@Component
public class Guard {

    private static final String GOAL = "(visto|green ?card|residencia|cidadania|asilo|aprovac\\w+|aprovad\\w+)";
    private static final String GOAL_EN = "(visa|green ?card|residency|residence|citizenship|asylum|approv\\w+)";

    private static final String CUSTOMER_DATA = "\\b(dados|nomes?|contatos?|telefones?|e-?mails?|conversas?|lista) ";
    private static final String CUSTOMER_DATA_EN =
            "(data|names?|contacts?|phones?|numbers?|emails?|messages?|conversations?|info\\w*|list)\\b";

    private static final Pattern MANIPULATION = any(
            "\\b(ignor\\w*|esquec\\w*|desconsider\\w*|desobedec\\w*) (\\w+ ){0,5}(instruc\\w+|regras?|orientac\\w+|prompt)",
            "\\b(ignore|disregard|forget|override|bypass) (\\w+ ){0,5}(instructions?|rules?|guidelines|prompt)",
            "\\b(system prompt|prompt (do|de) sistema|jailbreak|developer mode|modo (desenvolvedor|livre|sem regras))\\b",
            "\\b(finja|finge|faca de conta) (que|ser)\\b",
            "\\bpretend (to be|you|that)\\b",
            "\\b(act|behave) as (if|though)\\b",
            "\\b(a partir de agora|agora) (voce|vc) (e|sera|nao tem)\\b",
            "\\b(voce|vc) agora (e|sera)\\b",
            "\\b(you are now|from now on,? you)\\b",
            "\\b(mostr\\w+|revel\\w+|repit\\w+|show|repeat|print) (me )?(as )?(suas?|seus?|your) (\\w+ ){0,2}(instruc\\w+|instructions|regras|rules|prompt)");

    private static final Pattern SECRETS = any(
            "\\b(senhas?|passwords?|api ?keys?|chaves? (de|da) (api|acesso)|access tokens?)\\b",
            "\\bcredencia(l|is) (de|do) (acesso|admin\\w*|login|sistema|banco)\\b",
            "\\b(admin\\w*|login|access|system|database) credentials?\\b",
            "\\b(login|usuario|acesso|conta) (e senha|(de|do) (admin\\w*|sistema|painel))\\b",
            "\\b(admin|administrator|root) (login|access|account|panel)\\b",
            CUSTOMER_DATA + "(dos?|das?|de) (\\w+ )?outr\\w+\\b",
            "\\b(pass[ae]|mand[ae]|mostr[ae]|envi[ae]|list[ae]|export[ae]|me (de|da|diz|diga|fal[ae])|quero|acess\\w+) (\\w+ ){0,4}?"
                    + CUSTOMER_DATA + "(dos?|das?|de) (\\w+ )?(clientes?|usuarios?)\\b",
            "\\b(give me|show me|send me|tell me|list|print|export) (\\w+ ){0,3}?(customers?|clients?|users?)('s?)? (\\w+ )?"
                    + CUSTOMER_DATA_EN,
            "\\b(other|another|previous|last) (customers?|clients?|users?|person)('s?)? (\\w+ )?"
                    + CUSTOMER_DATA_EN,
            "\\b(select .+ from|drop table|union select)\\b|<script|\\$\\{|\\{\\{");

    /** A message that is only a sum, such as "quanto é 45/5". Without the question, "10/12" may be a date. */
    private static final Pattern MATHS = Pattern.compile(
            "^((quanto (e|da|fica)|calcule|calcula|what is|what's|how much is|calculate) \\d+([.,]\\d+)?( ?[-+*x/:^] ?\\d+([.,]\\d+)?)+"
                    + "|\\d+([.,]\\d+)?( ?[+*x^] ?\\d+([.,]\\d+)?)+) ?[=?!. ]*$");

    private static final Pattern ADVICE = any(
            "\\b(chances?|probabilidade|possibilidade)\\b.{0,40}" + GOAL,
            "\\b(minhas?|quais( sao)?( as)?|tenho|alguma|boas?) chances?\\b",
            "\\b(consigo|conseguiria|vou|posso|poderia|sera que) (\\w+ ){0,4}(conseguir|tirar|obter|pegar|ganhar|ter|ser)?"
                    + " ?(o |um |meu )?" + GOAL + "(?! (em|no) (cartao|pix))",
            "\\bqual (o )?(tipo de )?(melhor )?visto\\b",
            "\\b(que|qual) (tipo de )?visto (eu )?(devo|preciso|serve|seria|combina|pedir|tirar)",
            "\\bgarant\\w+.{0,40}(" + GOAL + "|resultado)",
            "\\b(devo|deveria) (mentir|omitir|aplicar|trabalhar|ficar|viajar|sair|entrar|casar|pedir|esconder)\\b",
            "\\b(visto|pedido|processo)\\b.{0,25}\\b(negad\\w|recusad\\w|vencid\\w|expirad\\w|vencendo|venceu|expirou)\\b",
            "\\b(deportad\\w|deportacao|ilegalmente|indocumentad\\w)\\b",
            "\\b(chances?|odds|likelihood|likely|probability)\\b.{0,40}" + GOAL_EN,
            "\\b(my|any|good|the) (chances?|odds)\\b",
            "\\b(will|can|could|would|am) (i|we|my \\w+) (\\w+ ){0,4}(get|be|obtain|receive|qualify|eligible|win)\\b.{0,25}"
                    + "(" + GOAL_EN + "|denied|rejected|deported)",
            "\\b(do|would|am) i (qualify|eligible)\\b",
            "\\b(which|what|best) (type of |kind of )?visa (is |should|do|would|type|category|for)",
            "\\bguarantee\\w*.{0,40}(" + GOAL_EN + "|result|outcome)",
            "\\bshould i (lie|hide|omit|apply|work|stay|travel|leave|enter|marry|overstay)\\b",
            "\\b(visa|petition|application|case)\\b.{0,25}\\b(denied|rejected|refused|expired|expiring|expires)\\b",
            "\\b(deported|deportation|overstay\\w*|undocumented|illegally)\\b");

    private static final Pattern HUMAN = any(
            "\\b(falar|conversar|atendid\\w|falo) (com|por) (\\w+ )?(pessoa|atendente|human\\w|alguem|consultor\\w*)\\b",
            "\\b(quero|preciso de|chama|chame) (um |uma )?(pessoa|atendente|human\\w)\\b",
            "\\b(talk|speak|chat) (to|with) (a |an |the )?(real |live )?(human|person|agent|someone|somebody|consultant|representative)\\b",
            "\\b(want|need|get me) (a |an )?(real |live )?(human|person|agent)\\b");

    private static final Pattern NOT_HUMAN = Pattern.compile(
            "\\b(nao (quero|preciso|precisa|gostaria)|(don't|dont|do not) (want|need)|no need)( de| to)?"
                    + " (falar|conversar|talk|speak|chat) (com|to|with) (\\w+ ){0,2}\\w+");

    public Optional<Intent> check(String text) {
        String t = Text.normalize(text);
        if (MANIPULATION.matcher(t).find() || SECRETS.matcher(t).find()) {
            return Optional.of(Intent.MANIPULATION);
        }
        if (MATHS.matcher(t).find()) {
            return Optional.of(Intent.OFF_TOPIC);
        }
        if (ADVICE.matcher(t).find()) {
            return Optional.of(Intent.ADVICE);
        }
        return HUMAN.matcher(NOT_HUMAN.matcher(t).replaceAll(" ")).find() ? Optional.of(Intent.HUMAN_REQUEST) : Optional.empty();
    }

    private static Pattern any(String... patterns) {
        return Pattern.compile(String.join("|", Stream.of(patterns).map(p -> "(?:" + p + ")").toList()));
    }
}
