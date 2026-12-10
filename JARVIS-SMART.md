# AURA OS 1.7.2 — Jarvis Smart
Atualização da versão 1.7.1, com a mesma identidade de aplicativo e migração de memória preservada.

## Cérebro local
- 158 assuntos iniciais (60 originais + 98 novos), 497 exemplos/variações de termos.
- Respostas locais, memória ensinável criptografada, capacidade de mostrar exemplos de assuntos já perguntados, cálculos falados por extenso (números simples / operações comuns).
- A primeira tentativa é sempre usar o conhecimento local quando aplicável; ao não encontrar conteúdo, pesquisa automática em fonte pública se ativada. Perguntas pessoais e identificadores detectados não são enviados automaticamente.
- Não é um LLM generativo. A consulta online traz trechos e referências, não uma verificação automática ou uma conclusão de pesquisa científica.

## Pesquisas públicas
No botão Pesquisar é possível escolher a fonte e desativar a pesquisa automática. Consultas explícitas são possíveis por texto ou voz. Não exigem chave de IA, mas precisam de internet. Apenas o termo atual é enviado ao serviço escolhido. Não envie dados pessoais, chaves ou segredos nas consultas.
- Wikipédia PT: MediaWiki Search e TextExtracts (introduções de artigos em português). Fonte geral que precisa ser cruzada com as referências originais. Texto sujeito à licença da página fonte.
- NASA: Image and Video Library, legendas originais em inglês; termos comuns como Marte são traduzidos para a consulta.
- Crossref: registros bibliográficos, títulos, periódico, DOI e ano quando disponíveis. Não é fonte de conclusões dos artigos.
- IBGE: API de localidades, busca de município por nome e UF, exemplo São João Batista SC.
- Se o serviço estiver indisponível, o aplicativo informa o erro. Não consulta outros domínios automaticamente.
- Links dos resultados têm botões e só abrem no navegador quando tocados. Conteúdo recebido nunca é executado como comando.

## Comandos
- Abrir YouTube, WhatsApp, Calculadora ou outro aplicativo instalado.
- Nome exato tem prioridade; nomes ambíguos abrem um seletor.
- Abrir câmera, relógio, configurações, Wi-Fi, Bluetooth, som, tela, armazenamento e economia de bateria (telas do Android).
- Mostrar aplicativos instalados; qual a bateria?; RAM disponível; informações do aparelho; lista de comandos.
- Data, hora e cálculos com o motor local.
- Comandos são processados somente quando iniciados pelo usuário e o aparelho está desbloqueado. Não há execução de shell, controle de outros aplicativos, ou alteração automática de configurações protegidas.

## Verificações
Execute tests/run-smart-tests.sh: testes do cérebro local e do reconhecimento de comandos, termos de pesquisa e cálculo. Consultas reais às quatro fontes foram testadas no ambiente de desenvolvimento. O fluxo Android (microfone, abertura de aplicativos e acesso à rede) ainda precisa de teste físico no celular.
