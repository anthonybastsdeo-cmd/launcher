# AURA OS 1.7.1 — Jarvis Local
Atualização do projeto Android original 1.7. Não foi alterado o ID do aplicativo (com.aurora.launcher).

## O que mudou
- Novo cérebro offline selecionado por padrão (inclusive na primeira abertura após a atualização).
- Reconhecimento de perguntas por TF-IDF e vizinhos mais próximos, com 60 assuntos e 208 exemplos iniciais, sem SDK de IA, modelos pesados ou serviço remoto.
- Calculadora com precedência de operadores, porcentagem, potências e decimais em português.
- Data e hora do dispositivo, contagem de palavras e resumo extrativo de texto.
- Exemplos de tópicos em resposta a "me dê um exemplo".
- Botões Ensinar e Memória, permitindo aprender, editar e apagar até 100 associações pergunta/resposta. A memória local é criptografada com AES-GCM e Android Keystore.
- Reconhecimento e síntese de voz offline se disponíveis no sistema. Não há fallback para reconhecimento de voz remoto no modo Local.
- Resposta desconhecida: informa que não sabe. Não inventa consulta à internet.
- Os modos Gemini e OpenAI que já existiam permanecem opcionais; não há integração nova com provedores externos. Chaves antigas continuam armazenadas, mas nunca são acessadas no modo Local.
- Diálogos com aviso de privacidade; trocar de modo limpa a conversa e evita enviar memória local a uma API.

## Limites
Este primeiro cérebro é uma IA pequena de classificação e recuperação de conhecimento, não um LLM que produz textos livres. Reconhecimento de linguagem é lexical; perguntas inéditas ou muito diferentes dos exemplos podem não funcionar. Ensinar adiciona exemplos, não faz treinamento de um LLM. Informações atuais não são consultadas. Resumos selecionam trechos existentes, não geram conteúdo novo.
O launcher e os modos externos originais continuam tendo acesso à rede quando usados; o fluxo de resposta do modo Local não realiza chamadas de rede.
O modo de voz offline depende do motor e do pacote de voz instalados no Android. O uso offline por texto não precisa disso.

## Compilar
Com Android SDK plataforma 35, Build Tools 35.0.0 e Java 17 ou 21:
`ANDROID_SDK_ROOT=/caminho/sdk AURORA_TEST_KEYSTORE=/caminho/chave-de-teste.p12 bash build-apk.sh`

Para atualizar APKs anteriores, use a mesma chave de assinatura. A chave privada não está incluída neste ZIP. O build script gera uma chave de teste nova se não houver uma anterior configurada.

## Testar o núcleo
`bash tests/run-local-tests.sh`
46 verificações de inferência, recuperação de memória, operações matemáticas, limites, respostas desconhecidas e ferramentas de texto/tempo. Os testes são executáveis no Java, sem Android ou internet. A integração Android e o armazenamento Keystore ainda necessitam de testes em aparelho físico.

## Treinamento 2 — biblioteca ampliada
- `JarvisStudyMore.java` acrescenta 75 temas curados (história do Brasil e do mundo, geografia, ciências, saúde básica, finanças, tecnologia, segurança digital, estudo, matemática, inglês e cidadania), sem duplicar os 60 tópicos do cérebro nem a biblioteca anterior.
- Cada tema foi avaliado com 6 formas de perguntar (título, apelidos, "o que é…", "me explique…", "fale sobre…", "explique…"): 4.302 de 4.302 reconhecimentos corretos, sem piorar os temas antigos.
- Total agora: 240 tópicos e 745 formas de perguntar. Continua sendo recuperação de conhecimento, não um modelo de linguagem: perguntas fora desses temas dependem da pesquisa ou de uma resposta "não sei".
