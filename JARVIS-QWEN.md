# Jarvis — Qwen nativo

Abra Jarvis > Cérebro > Qwen 2.5 1.5B > Baixar modelo. Aguarde a verificação SHA-256, selecione Ativar e envie uma pergunta. O motor llama.cpp é iniciado automaticamente no próprio aparelho. O modelo oficial Q4_K_M tem 1.117.320.736 bytes (1,12 GB). Não é necessário baixar o modelo de novo para cada conversa.

O APK inclui os binários CPU Android ARM64 de llama.cpp b13006, publicados em https://github.com/ggml-org/llama.cpp/releases/tag/b13006, licença MIT preservada em assets/licenses/llama.cpp-MIT.txt. Os símbolos de depuração foram removidos com binutils 2.44 para reduzir o tamanho. SHA-256 do arquivo distribuído original: 375df57bf9f20b9b7e2842d4834ca88e8db3709a61e4efccb28855ae216a9cb1.

A versão do modelo está fixada em https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/blob/dd26da440ef0330c47919d1ecae0966d24022222/qwen2.5-1.5b-instruct-q4_k_m.gguf (Apache-2.0). O Android gerencia o download em segundo plano para o armazenamento próprio do Jarvis. Modelos baixados pela versão anterior podem ser reaproveitados pelo registro de download existente; se necessário, são copiados para o armazenamento do app. O arquivo original não é apagado automaticamente.

O processo local usa porta efêmera em 127.0.0.1, autenticação por sessão e sem interface web. Contexto inicial de 2048 tokens, 3 threads CPU, 384 tokens por resposta. O processo é encerrado ao fechar o painel Jarvis. O download não envia informações das conversas. Pesquisas explícitas na web permanecem disponíveis quando há internet. A disponibilidade e velocidade dependem da memória e do Android ARM64 (motor compilado para API 28+). APK compilado e verificado; execução real do modelo ainda precisa ser validada em aparelho Android.

## 1.31.0: dois modelos
O menu Cérebro oferece também Qwen 2.5 0.5B Instruct Q4_K_M (491.400.032 bytes, SHA-256 74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db). Cada modelo possui download e verificação próprios, com o mesmo motor nativo. A troca encerra o processo anterior antes de carregar o próximo. O modelo menor tende a consumir menos memória e tem menor capacidade de resposta. Fonte: https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF

## 1.32.0: Qwen + Fish Audio juntos, novo visual
Os modelos locais (Qwen 1.5B e 0.5B) agora podem falar com a voz do Fish Audio. O Qwen gera a resposta no aparelho; só o texto da resposta é enviado ao Fish Audio para virar áudio. Em Voz > Jarvis · Fish Audio há a chave "Usar também com os modelos locais", ligada por padrão. Sem internet, ou com a chave desligada, fala a voz do Android. Novo orbe animado (repouso, ouvindo, pensando, falando), painel e botões em cápsulas no estilo iOS. Código verificado só quanto à sintaxe; compilar e testar em aparelho ainda é necessário.
