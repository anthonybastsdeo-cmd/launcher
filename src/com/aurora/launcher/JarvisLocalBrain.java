package com.aurora.launcher;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Small, retrieval-based machine learning model. Supervised examples are converted
 * to TF-IDF vectors; nearest-neighbour inference selects an answer from a local
 * knowledge base or an explicitly taught example. No networking or remote model.
 */
final class JarvisLocalBrain {
    static final Locale PT = new Locale("pt","BR");
    static final int MAX_LESSONS = 100;
    private static final String UNKNOWN = "Ainda não sei responder isso com confiança. Posso explicar assuntos de tecnologia, matemática e ciências, fazer contas, resumir um texto que você colar ou aprender uma pergunta pelo botão Ensinar.";
    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "a","o","as","os","de","da","do","das","dos","um","uma","uns","umas","e","em","no","na","nos","nas",
            "para","por","que","qual","quais","me","eu","voce","se","isso","isto","sobre","ser","como","eh","sao",
            "esta","estao","mais","meu","minha","pode","poderia","explique","explica","defina","definir","diga",
            "diz","fale","fala","queria","quero","saber","significa","jarvis","favor","com","seu","sua","funciona"));
    private static final Pattern MATH_CHARS = Pattern.compile("[0-9.,+*/()^%\\-\\s]+");
    private static final Pattern NUMERIC = Pattern.compile(".*[0-9].*");

    static final class Lesson {
        final String question, answer;
        Lesson(String question, String answer) { this.question = question; this.answer = answer; }
    }
    static final class Result {
        final String text, source, topic, example;
        Result(String text, String source, String topic, String example) {
            this.text = text; this.source = source; this.topic = topic; this.example = example;
        }
    }
    private static final class Item {
        final String topic, answer, example;
        final String[] prompts;
        final boolean learned;
        Item(String topic, String answer, String example, boolean learned, String... prompts) {
            this.topic=topic; this.answer=answer; this.example=example; this.learned=learned; this.prompts=prompts;
        }
    }
    private static Item k(String topic, String answer, String example, String... prompts) {
        return new Item(topic, answer, example, false, prompts);
    }
    private static final Item[] BASE = {
        k("Saudação", "Olá! Sou o Jarvis Local. Posso ajudar com estudos, tecnologia e contas, mesmo sem internet.", "Experimente: quanto é 12 * 8?", "oi", "ola", "bom dia", "boa tarde", "boa noite", "e ai", "tudo bem"),
        k("Identidade", "Sou o Jarvis Local, um assistente do AURA OS. Uso um modelo leve de reconhecimento de perguntas e uma base de conhecimento no próprio aparelho. Não sou um grande modelo de linguagem.", "Você pode me ensinar uma pergunta e uma resposta pelo botão Ensinar.", "quem e voce", "quem voce e", "qual seu nome", "o que e jarvis", "voce e uma ia", "quem criou voce"),
        k("Privacidade", "O modo Local processa as perguntas do próprio aplicativo no aparelho e não chama serviços de IA na internet. Sua memória ensinada fica no celular. Para falar, o modo Local usa apenas reconhecimento e voz offline quando disponíveis.", "Se a voz offline não estiver disponível, use o campo de texto.", "funciona sem internet", "modo offline", "sem api", "voce envia dados", "privacidade do jarvis", "como funciona jarvis local", "como voce funciona"),
        k("Aprendizado", "Toque em Ensinar, escreva uma pergunta e a resposta que deseja guardar. O cérebro local aprende a recuperar essa resposta quando encontrar uma pergunta parecida. Não preciso baixar modelos ou usar contas.", "Pergunta: qual é meu projeto? Resposta: AURA OS. Evite guardar informações pessoais ou senhas.", "como te ensinar", "como voce aprende", "aprender novas perguntas", "ensinar jarvis", "adicionar memoria", "treinar jarvis"),
        k("Capacidades", "Posso explicar conteúdos de uma base local, calcular expressões, dizer a data e a hora do aparelho, resumir trechos fornecidos e usar respostas que você me ensinou. Para informações atuais ou perguntas desconhecidas, eu aviso quando não sei.", "Digite: resuma: seguido de um texto com várias frases.", "o que voce sabe fazer", "o que voce pode fazer", "ajuda", "comandos", "funcoes do jarvis", "como usar"),
        k("Inteligência artificial", "Inteligência artificial é o desenvolvimento de sistemas que realizam tarefas como reconhecer padrões, classificar informações e gerar previsões ou textos. Nem toda IA é um chatbot generativo.", "Um filtro de spam aprende padrões de mensagens para classificá-las.", "o que e inteligencia artificial", "o que e ia", "como funciona ia", "definicao de inteligencia artificial"),
        k("Aprendizado de máquina", "Aprendizado de máquina é uma área da IA em que um sistema usa exemplos para identificar padrões e tomar decisões. Treinar significa ajustar sua representação ou parâmetros com dados.", "Um classificador treinado com exemplos de animais reconhece características comuns.", "machine learning", "aprendizado de maquina", "como treinar uma ia", "o que e treinamento de ia"),
        k("Redes neurais", "Redes neurais são modelos matemáticos formados por camadas de operações que combinam entradas com pesos. Durante o treinamento, os pesos são ajustados para melhorar a previsão.", "Uma rede pode receber pixels de uma imagem e prever qual objeto está nela.", "rede neural", "redes neurais", "neuronios artificiais"),
        k("LLM", "Um LLM é um modelo de linguagem de grande porte, treinado com muitos textos para prever e produzir sequências de palavras ou tokens. Rodar um LLM local exige memória e processamento.", "Modelos compactos e quantizados reduzem o espaço em comparação com modelos maiores.", "llm", "modelo de linguagem", "como funciona modelo de linguagem", "modelo generativo"),
        k("API", "Uma API é uma interface que permite que programas troquem dados seguindo regras definidas. Ela pode funcionar pela internet ou dentro de um aplicativo.", "Um aplicativo de clima consulta uma API para obter dados de previsão.", "api", "o que e uma api", "como funciona api", "api de inteligencia artificial"),
        k("Chave de API", "Uma chave de API é uma credencial que identifica e autoriza solicitações a um serviço. Trate-a como uma senha: não compartilhe, não publique e não coloque diretamente no código.", "Use armazenamento seguro ou variáveis de ambiente para proteger chaves em seus projetos.", "chave api", "api key", "token da api", "proteger chave api"),
        k("Algoritmo", "Um algoritmo é uma sequência de instruções para resolver um problema. Pode ser representado por pseudocódigo, fluxograma ou código de programação.", "Para calcular a média, some os valores e divida pela quantidade.", "algoritmo", "o que e algoritmo", "como funciona algoritmo"),
        k("HTML", "HTML é uma linguagem de marcação usada para estruturar uma página web. Elementos representam títulos, parágrafos, links e outras partes do conteúdo.", "Exemplo: <h1>Olá!</h1> cria um título de nível 1.", "html", "linguagem html", "para que serve html"),
        k("CSS", "CSS define a apresentação visual de uma página, como cores, espaçamento, tipografia, sombras e layout.", "Exemplo: .card { border-radius: 20px; } arredonda os cantos de um elemento da classe card.", "css", "linguagem css", "como estilizar uma pagina"),
        k("JavaScript", "JavaScript é uma linguagem de programação usada para adicionar lógica e interação a páginas e aplicativos.", "Exemplo: console.log(2 + 3) mostra 5 no console.", "javascript", "js", "linguagem javascript"),
        k("Java", "Java é uma linguagem de programação de propósito geral. Em Android, o código Java pode ser compilado para o formato DEX executado pelo Android Runtime.", "Exemplo: int total = 2 + 3; cria um número inteiro com valor 5.", "java", "linguagem java", "java android"),
        k("Kotlin", "Kotlin é uma linguagem de programação que funciona no ecossistema Java e é amplamente utilizada no desenvolvimento Android.", "Exemplo: val nome = \"AURA\" declara uma referência somente leitura.", "kotlin", "linguagem kotlin"),
        k("Python", "Python é uma linguagem com sintaxe legível, usada em automação, análise de dados, ciência e inteligência artificial.", "Exemplo: print(2 + 3) imprime 5.", "python", "linguagem python"),
        k("APK", "APK é o pacote de instalação de um aplicativo Android. Inclui manifesto, recursos e código compilado. Para instalar, precisa de uma assinatura válida.", "Um projeto Java pode ser compilado com AAPT2, javac, D8, zipalign e apksigner.", "apk", "o que e apk", "como zip vira apk", "como criar apk", "compilar aplicativo android"),
        k("Android", "Android é um sistema operacional baseado no kernel Linux, com uma estrutura de aplicativos, permissões e serviços. Muitos aparelhos usam uma interface personalizada pelo fabricante.", "O AURA OS é um launcher: muda a tela inicial sem substituir o sistema Android.", "android", "sistema android", "o que e android"),
        k("Launcher", "Um launcher é o aplicativo responsável pela tela inicial e pela abertura de apps. Ele pode personalizar ícones, widgets, pastas e animações sem trocar o sistema operacional.", "AURA OS é um exemplo de launcher Android.", "launcher", "tela inicial", "o que e aura os", "launcher android"),
        k("Liquid Glass", "Um efeito de vidro translúcido pode combinar uma superfície semitransparente, desfoque, bordas iluminadas e reflexos. Em um aparelho com pouca memória, diminuir efeitos simultâneos ajuda no desempenho.", "Use sombras leves, bordas com brilho e desfoque moderado em vez de aplicar blur em cada cartão.", "liquid glass", "glassmorphism", "efeito de vidro", "vidro translucido"),
        k("RAM", "RAM é a memória temporária usada por programas e pelo sistema enquanto funcionam. Armazenamento interno é outra coisa: guarda arquivos e aplicativos mesmo após desligar.", "Um jogo pode ocupar 2 GB de armazenamento e usar uma quantidade diferente de RAM.", "ram", "memoria ram", "diferenca ram armazenamento"),
        k("Processador", "O processador executa instruções dos programas. Seu desempenho depende da arquitetura, quantidade de núcleos, frequência, temperatura e tarefa executada.", "Uma tarefa simples pode usar um núcleo, enquanto outras podem dividir trabalho entre vários.", "cpu", "processador", "o que e cpu"),
        k("GPU", "A GPU é especializada em executar muitas operações em paralelo, especialmente cálculo gráfico e renderização.", "Sombras, iluminação e efeitos de jogos são tarefas frequentemente processadas pela GPU.", "gpu", "placa grafica", "processador grafico"),
        k("FPS", "FPS significa quadros por segundo. Uma taxa mais alta pode tornar o movimento mais fluido, mas estabilidade dos quadros também importa.", "A 60 FPS, cada quadro tem cerca de 16,7 milissegundos de tempo.", "fps", "quadros por segundo", "o que e fps", "fluidez jogos"),
        k("Ping", "Ping é uma medida de latência de comunicação, normalmente em milissegundos. Em jogos online, valores altos ou instáveis podem causar atraso nas ações.", "Wi-Fi com sinal fraco, congestionamento e distância do servidor podem aumentar a latência.", "ping", "latencia", "ping alto", "lag internet"),
        k("Desempenho", "Para melhorar o desempenho de jogos, reduza efeitos gráficos, feche apps pesados que não estiver usando, evite superaquecimento e use uma conexão estável. Não desative serviços essenciais do sistema.", "Teste uma configuração por vez e compare a estabilidade dos FPS.", "melhorar desempenho celular", "otimizar jogos", "aumentar fps", "celular travando"),
        k("Bateria", "A bateria fornece energia ao aparelho. Calor excessivo, brilho alto, jogos pesados e sinal fraco podem aumentar o consumo. Use carregadores e cabos confiáveis.", "Diminuir o brilho e deixar o celular em local ventilado pode reduzir aquecimento.", "bateria celular", "economizar bateria", "consumo bateria", "aquecimento celular"),
        k("Frações", "Uma fração representa uma divisão ou parte de um todo: em 3/4, o numerador é 3 e o denominador é 4. Para somar frações de denominadores diferentes, procure um denominador comum.", "1/2 + 1/4 = 2/4 + 1/4 = 3/4.", "fracao", "fracoes", "somar fracoes", "denominador numerador"),
        k("Divisores", "Um divisor de um número inteiro é um número que o divide sem deixar resto. Por exemplo, 1, 2, 3 e 6 são divisores de 6.", "6 ÷ 3 = 2, sem resto.", "divisor", "divisores", "o que sao divisores"),
        k("Múltiplos", "Múltiplos de um inteiro são os resultados da multiplicação desse inteiro por números inteiros.", "Os múltiplos positivos de 5 incluem 5, 10, 15 e 20.", "multiplos", "multiplo", "o que sao multiplos"),
        k("MMC", "MMC significa mínimo múltiplo comum: o menor múltiplo positivo que dois ou mais números têm em comum.", "MMC de 4 e 6 é 12.", "mmc", "minimo multiplo comum"),
        k("MDC", "MDC significa máximo divisor comum: o maior divisor positivo que dois ou mais números compartilham.", "MDC de 12 e 18 é 6.", "mdc", "maximo divisor comum"),
        k("Porcentagem", "Porcentagem significa uma proporção por cem. Para calcular p% de um valor, multiplique o valor por p e divida por 100.", "20% de 80 = 80 × 20 ÷ 100 = 16.", "porcentagem", "percentual", "como calcular porcentagem"),
        k("Equação", "Uma equação é uma igualdade que pode conter incógnitas. Resolver é encontrar valores que tornam a igualdade verdadeira.", "Em x + 3 = 10, subtraia 3 de ambos os lados para encontrar x = 7.", "equacao", "equacoes", "incognita", "equacao primeiro grau"),
        k("Área", "Área mede a superfície de uma figura. A área de um retângulo é base vezes altura.", "Um retângulo de 5 m por 3 m tem 15 m² de área.", "area", "area retangulo", "calcular area", "area quadrado"),
        k("Perímetro", "Perímetro é a medida total do contorno de uma figura. Some o comprimento de seus lados.", "Um quadrado de lado 4 cm tem perímetro de 16 cm.", "perimetro", "perimetro quadrado"),
        k("Potência", "A potenciação representa multiplicações repetidas de uma base por ela mesma quando o expoente é inteiro positivo.", "2³ = 2 × 2 × 2 = 8.", "potenciacao", "potencia matematica", "expoente"),
        k("Números primos", "Um número primo é um inteiro maior que 1 com exatamente dois divisores positivos: 1 e ele mesmo.", "2, 3, 5, 7 e 11 são números primos; 1 não é primo.", "numero primo", "numeros primos", "primos"),
        k("Fotossíntese", "Na fotossíntese, plantas, algas e alguns microrganismos usam energia luminosa para produzir matéria orgânica. Nas plantas, água e gás carbônico participam do processo e oxigênio é liberado.", "Uma folha verde usa a energia da luz para produzir moléculas orgânicas.", "fotossintese", "como planta produz alimento"),
        k("Meio ambiente", "Meio ambiente é o conjunto de elementos naturais e sociais que cercam os seres vivos. Preservá-lo envolve reduzir poluição, proteger biodiversidade e usar recursos de forma responsável.", "Separar resíduos, economizar água e preservar vegetação são atitudes úteis.", "meio ambiente", "preservar natureza", "preservacao ambiental"),
        k("Ciclo da água", "O ciclo da água envolve evaporação, condensação, precipitação, infiltração e escoamento. A água circula entre atmosfera, superfície e solo.", "O calor do Sol evapora água; o vapor pode condensar formando nuvens.", "ciclo da agua", "evaporacao chuva", "como se forma chuva"),
        k("Sistema Solar", "O Sistema Solar inclui o Sol e os objetos ligados gravitacionalmente a ele, como os oito planetas, luas, asteroides e cometas.", "Mercúrio, Vênus, Terra, Marte, Júpiter, Saturno, Urano e Netuno são os oito planetas.", "sistema solar", "planetas sistema solar", "quais os planetas"),
        k("Marte", "Marte é o quarto planeta do Sistema Solar. É um planeta rochoso, de atmosfera rarefeita e rica em dióxido de carbono. Missões robóticas estudam seu ambiente.", "Rovers exploram rochas e vestígios de condições ambientais do passado.", "marte", "planeta marte", "o que e marte"),
        k("Gravidade", "Gravidade é a interação associada à massa e à energia. Na Terra, ela explica a queda de objetos e mantém a atmosfera e os oceanos ligados ao planeta.", "Quando você solta uma bola, ela acelera em direção ao chão.", "gravidade", "forca gravitacional"),
        k("Átomo", "Um átomo é uma unidade básica de um elemento químico. Possui um núcleo com prótons e geralmente nêutrons, rodeado por elétrons.", "O hidrogênio mais comum possui um próton e um elétron no estado neutro.", "atomo", "atomos", "proton neutron eletron"),
        k("Estados da matéria", "Sólido, líquido e gasoso são estados comuns da matéria. Mudanças de estado acontecem, por exemplo, com variações de temperatura e pressão.", "Gelo derrete em água líquida, que pode evaporar.", "estados da materia", "solido liquido gasoso", "mudanca estado fisico"),
        k("Energia", "Energia é uma grandeza física associada à capacidade de realizar trabalho ou provocar transformações. Pode estar presente em diferentes formas.", "Uma pilha transforma energia química em energia elétrica.", "energia fisica", "formas de energia", "o que e energia"),
        k("Terra", "A Terra é o terceiro planeta do Sistema Solar. Possui água líquida abundante na superfície e condições que sustentam a vida conhecida.", "A rotação terrestre está associada à alternância entre dia e noite.", "planeta terra", "rotacao da terra", "dia e noite"),
        k("Substantivo", "Substantivo é uma classe de palavras usada para nomear seres, objetos, lugares, sentimentos e conceitos.", "Em 'A criança lê um livro', criança e livro são substantivos.", "substantivo", "substantivos"),
        k("Verbo", "Verbo é uma classe de palavras que expressa ações, estados, processos ou acontecimentos, variando em tempo, modo e pessoa.", "Em 'Eu estudo', estudo é uma forma do verbo estudar.", "verbo", "verbos"),
        k("Adjetivo", "Adjetivo é uma palavra que caracteriza ou qualifica um substantivo.", "Em 'céu azul', azul caracteriza céu.", "adjetivo", "adjetivos"),
        k("Redação", "Uma redação pode ser organizada com introdução, desenvolvimento e conclusão. Apresente o tema, desenvolva argumentos com exemplos e finalize retomando a ideia principal.", "Tema: meio ambiente. Introduza o problema, explique causas e consequências, e conclua com ações possíveis.", "redacao", "como fazer redacao", "escrever texto escolar"),
        k("Estudo", "Um jeito de estudar é escolher um objetivo pequeno, ler ou assistir à explicação, tentar exercícios sem consultar a resposta e revisar os próprios erros.", "Experimente 20 minutos de estudo, uma pausa breve e cinco minutos de revisão.", "como estudar", "plano de estudo", "dicas de estudo", "organizar estudos", "aprender melhor"),
        k("Internet", "A internet é uma rede mundial de redes conectadas. Protocolos permitem que computadores troquem informações; a web é um dos serviços que funciona sobre a internet.", "Ao acessar um site, o navegador faz solicitações a servidores.", "internet", "como funciona internet", "rede internet"),
        k("Wi-Fi", "Wi-Fi é uma tecnologia de comunicação sem fio para conectar dispositivos a uma rede local. A qualidade do sinal depende de obstáculos, interferência e distância.", "Aproximar-se do roteador pode melhorar a conexão se houver sinal fraco.", "wifi", "wi fi", "rede sem fio"),
        k("Segurança digital", "Boas práticas de segurança digital incluem senhas únicas, autenticação em duas etapas, atualizações, cuidado com arquivos desconhecidos e nunca compartilhar códigos de acesso.", "Confira o remetente e o domínio antes de abrir um link inesperado.", "seguranca digital", "proteger conta", "phishing", "senha segura"),
        k("Agradecimento", "De nada! Se quiser continuar, posso explicar outro assunto ou aprender uma nova pergunta.", "", "obrigado", "obrigada", "valeu", "agradeco", "muito obrigado"),
        k("Despedida", "Até mais! Volte quando quiser estudar ou testar o Jarvis Local.", "", "tchau", "ate logo", "adeus")
    };

    private final List<Item> items = new ArrayList<>();
    private final Map<String,Double> idf = new HashMap<>();
    private final List<Vector> examples = new ArrayList<>();
    private Result previous;

    private static final class Vector {
        final Item item;
        final String text;
        final Map<String,Double> weights;
        Vector(Item item, String text, Map<String,Double> weights) { this.item=item; this.text=text; this.weights=weights; }
    }

    JarvisLocalBrain(List<Lesson> lessons) {
        items.addAll(Arrays.asList(BASE));
        for (Lesson l : lessons) {
            if (l != null && !normalize(l.question).isEmpty() && l.answer != null && !l.answer.trim().isEmpty())
                items.add(new Item("Memória ensinada", l.answer.trim(), "", true, l.question));
        }
        Map<String,Integer> df = new HashMap<>();
        int count = 0;
        for (Item item : items) for (String prompt : item.prompts) {
            count++;
            for (String token : features(prompt).keySet()) df.put(token, df.getOrDefault(token,0)+1);
        }
        for (Map.Entry<String,Integer> e : df.entrySet())
            idf.put(e.getKey(), Math.log((count+1.0)/(e.getValue()+1.0))+1.0);
        for (Item item : items) for (String prompt : item.prompts)
            examples.add(new Vector(item, normalize(prompt), vector(prompt)));
    }

    int topics() { return BASE.length; }
    int examples() { return examples.size(); }
    static String normalize(String text) {
        if (text == null) return "";
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]+", " ").replaceAll("\\s+", " ").trim();
    }
    static String canonical(String text) {
        return normalize(text);
    }
    private static List<String> words(String value) {
        String normalized = normalize(value);
        List<String> words = new ArrayList<>();
        if (!normalized.isEmpty()) for (String s : normalized.split(" "))
            if (!STOP.contains(s) && s.length() > 1) words.add(s);
        if (words.isEmpty() && !normalized.isEmpty()) words.addAll(Arrays.asList(normalized.split(" ")));
        return words;
    }
    private static Map<String,Integer> features(String value) {
        List<String> words = words(value);
        Map<String,Integer> features = new HashMap<>();
        for (String token : words) features.put("w:"+token, features.getOrDefault("w:"+token,0)+1);
        for (int i=1; i<words.size(); i++) features.put("b:"+words.get(i-1)+":"+words.get(i),1);
        return features;
    }
    private Map<String,Double> vector(String value) {
        Map<String,Double> weights = new HashMap<>();
        double norm = 0;
        for (Map.Entry<String,Integer> e : features(value).entrySet()) {
            // Unseen features deliberately reduce similarity to prevent confident guesses.
            double w = (1+Math.log(e.getValue()))*idf.getOrDefault(e.getKey(),5.0)
                    * (e.getKey().startsWith("b:") ? .65 : 1);
            weights.put(e.getKey(),w); norm += w*w;
        }
        if (norm > 0) {
            double length = Math.sqrt(norm);
            for (Map.Entry<String,Double> e : weights.entrySet()) e.setValue(e.getValue()/length);
        }
        return weights;
    }
    private static double similarity(Map<String,Double> a, Map<String,Double> b) {
        double sum = 0;
        for (Map.Entry<String,Double> e : a.entrySet()) sum += e.getValue()*b.getOrDefault(e.getKey(),0.0);
        return sum;
    }

    Result reply(String question) { return reply(question, new Date()); }

    Result reply(String question, Date now) {
        String raw = question == null ? "" : question.trim();
        String q = normalize(raw);
        if (q.isEmpty()) return new Result("Digite uma pergunta ou uma expressão matemática.", "Local", "", "");
        // Explicit tools; no evaluation of executable code or arbitrary commands.
        if (q.matches("(que|qual) (dia|data) (e )?(hoje|agora)") || q.matches("(qual a |qual e a |qual |me diga a )?data( de hoje| atual)?") || q.equals("que dia e hoje") || q.equals("dia de hoje")) {
            return remember(new Result("Hoje é " + new SimpleDateFormat("EEEE, dd 'de' MMMM 'de' yyyy", PT).format(now) + ".", "Relógio local", "Data", ""));
        }
        if (q.matches("(que horas( sao| e)?|qual (e )?a hora|hora( atual)?|horario atual)( agora)?")) {
            return remember(new Result("Agora são " + new SimpleDateFormat("HH:mm", PT).format(now) + ", de acordo com o relógio do aparelho.", "Relógio local", "Hora", ""));
        }
        if (q.matches("(me (de|da|mostre) )?(um )?exemplo( disso| por favor)?") || q.equals("exemplifique") || q.equals("explique melhor") || q.equals("me explique melhor")) {
            if (previous != null && !previous.topic.isEmpty()) {
                String answer = previous.example.isEmpty() ? previous.text : previous.example;
                return new Result(answer, previous.source, previous.topic, previous.example);
            }
            return new Result("Primeiro faça uma pergunta; depois posso mostrar um exemplo do assunto quando estiver disponível.", "Local", "", "");
        }
        String[] mathPrefixes = {"quanto é", "quanto e", "calcule", "calcular", "resolva", "quanto dá", "quanto da"};
        String expression = raw;
        String low = raw.toLowerCase(PT);
        for (String prefix : mathPrefixes) {
            if (low.startsWith(prefix+" ") || low.startsWith(prefix+":")) { expression = raw.substring(prefix.length()).trim().replaceFirst("^:\\s*", ""); break; }
        }
        expression = expression.replace('×','*').replace('÷','/').replace('−','-').replaceFirst("[?=]\\s*$", "").trim();
        if (expression.length() <= 200 && MATH_CHARS.matcher(expression).matches() && NUMERIC.matcher(expression).matches()) {
            try {
                double value = new MathParser(expression).calculate();
                String result = BigDecimal.valueOf(value).round(new java.math.MathContext(12)).stripTrailingZeros().toPlainString();
                return remember(new Result(expression + " = " + result.replace('.', ','), "Calculadora local", "Cálculo", ""));
            } catch (IllegalArgumentException e) {
                return new Result("Não consegui calcular essa expressão. Confira os números, operadores e parênteses. Não é possível dividir por zero.", "Calculadora local", "", "");
            }
        }
        int colon = raw.indexOf(':');
        if (colon > 0) {
            String operation = normalize(raw.substring(0,colon));
            String content = raw.substring(colon+1).trim();
            if (operation.equals("resuma") || operation.equals("resumir") || operation.equals("resumo"))
                return remember(new Result(summarize(content), "Resumo extrativo local", "Resumo", ""));
            if (operation.equals("conte palavras") || operation.equals("contar palavras")) {
                int count = content.isEmpty() ? 0 : content.split("\\s+").length;
                return remember(new Result("O trecho contém aproximadamente " + count + " palavras.", "Ferramenta local", "Contagem", ""));
            }
        }
        Vector best = null;
        double bestScore = 0, secondScore = 0;
        Map<String,Double> query = vector(raw);
        Map<Item,Double> scores = new LinkedHashMap<>();
        for (Vector v : examples) {
            if (q.equals(v.text)) {
                if (v.item.learned) return remember(from(v.item));
                best = v; bestScore = 1;
            }
            double score = similarity(query,v.weights);
            scores.put(v.item, Math.max(scores.getOrDefault(v.item,0.0),score));
        }
        if (bestScore==1) return remember(from(best.item));
        Item winner = null;
        double winnerScore = 0;
        for (Map.Entry<Item,Double> e : scores.entrySet()) {
            double score = e.getValue();
            if (score > winnerScore) {
                secondScore = winnerScore; winnerScore=score; winner=e.getKey();
            } else if (score > secondScore) secondScore=score;
        }
        // Require confident and reasonably unambiguous matches; learned content is
        // even more conservative so a one-word coincidence cannot expose a note.
        if (winner != null && winnerScore >= (winner.learned ? .84 : .63)
                && (winnerScore - secondScore >= .07 || winnerScore >= .96))
            return remember(from(winner));
        previous = null;
        return new Result(UNKNOWN, "Local · sem resposta confiável", "", "");
    }

    private Result remember(Result r) { previous=r; return r; }
    private static Result from(Item item) {
        return new Result(item.answer, item.learned ? "Memória ensinada · local" : "Conhecimento local",
                item.topic, item.example);
    }

    static String summarize(String content) {
        if (content.trim().isEmpty()) return "Cole um texto depois de resuma:.";
        if (content.length()>10000) content=content.substring(0,10000);
        String[] sentences = content.split("(?<=[.!?])\\s+|[\\r\\n]+");
        if (sentences.length<=3) return content;
        Map<String,Integer> frequencies = new HashMap<>();
        for (String word : words(content)) frequencies.put(word,frequencies.getOrDefault(word,0)+1);
        List<Integer> ranked = new ArrayList<>();
        Map<Integer,Double> scores = new HashMap<>();
        for (int i=0; i<sentences.length; i++) {
            List<String> terms=words(sentences[i]);
            double score=0;
            for (String term:terms) score+=frequencies.getOrDefault(term,0);
            if (!terms.isEmpty()) score/=Math.sqrt(terms.size());
            scores.put(i,score+(i==0?.5:0)); ranked.add(i);
        }
        ranked.sort((a,b)->Double.compare(scores.get(b),scores.get(a)));
        List<Integer> chosen = new ArrayList<>(ranked.subList(0,Math.min(3,ranked.size())));
        Collections.sort(chosen);
        StringBuilder summary=new StringBuilder("Resumo de trechos do seu texto:\n");
        for (int i:chosen) summary.append("• ").append(sentences[i].trim()).append("\n");
        return summary.toString().trim();
    }

    private static final class MathParser {
        private final String s;
        private int pos, depth;
        MathParser(String value) { s=value.replace(',', '.').replaceAll("\\s+", ""); }
        double calculate() { double v=expr(); if (pos!=s.length() || !Double.isFinite(v) || Math.abs(v)>1e20) fail(); return v; }
        double expr() { double v=term(); while (true) { if (take('+')) v+=term(); else if (take('-')) v-=term(); else return v; } }
        double term() { double v=unary(); while (true) { if (take('*')) v*=unary(); else if (take('/')) {double d=unary(); if(d==0) fail(); v/=d;} else return v; } }
        double unary() {
            if (++depth>60) fail();
            double v;
            if(take('+')) v=unary(); else if(take('-')) v=-unary(); else v=power();
            depth--; return v;
        }
        double power() {
            double v=primary();
            if(take('%')) v/=100;
            if(take('^')) v=Math.pow(v,unary());
            return v;
        }
        double primary() {
            if(take('(')) {double v=expr(); if(!take(')')) fail(); return v;}
            int start=pos, dots=0;
            while(pos<s.length()) {char c=s.charAt(pos); if(c=='.'){if(++dots>1) fail();pos++;} else if(c>='0'&&c<='9'){pos++;} else break;}
            if(start==pos) fail();
            try { return Double.parseDouble(s.substring(start,pos)); } catch(NumberFormatException e){ fail(); return 0; }
        }
        boolean take(char c) { if(pos<s.length()&&s.charAt(pos)==c){pos++;return true;} return false; }
        private void fail(){ throw new IllegalArgumentException("invalid expression"); }
    }
}
