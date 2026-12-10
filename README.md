# AURA OS 1.42.0 — Final Visual

Repositório público do launcher Android AURA OS, com Liquid Glass e Jarvis.

**Estado:** código-fonte ainda não importado. A publicação de código aberto sob Apache-2.0 para o código próprio está preparada no pacote de importação, com preservação das licenças de terceiros. Confirme os direitos de redistribuição antes de enviar o pacote.

## Importação e APK de teste

1. Envie `AURA-OS-1.42.0-OpenSource.zip` à raiz da branch main pelo menu Add file > Upload files.
2. Em Actions, selecione `Importar AURA OS e compilar APK de teste` e execute Run workflow. O workflow confere o SHA-256, importa o código, registra o commit e tenta compilar o APK.
3. Se o build for bem-sucedido, baixe o artefato AURA-OS-1.42.0-Teste na execução. O APK é assinado com chave de teste, não com uma chave de distribuição permanente. O workflow Compilar APK permite novos builds.

Testes JVM locais: 46 testes do cérebro local e 49 smart passaram; a simulação de conversas registrou falhas. Compilação Android e testes em aparelho ainda pendentes. Não existe APK desta revisão publicado neste repositório até o momento.

Contribuições por fork e pull request após a importação. Não envie chaves, tokens ou dados pessoais.
