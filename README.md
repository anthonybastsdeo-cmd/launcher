# AURA OS — Launcher Android

Repositório privado do projeto AURA OS. Versão de referência: 1.42.0 (versionCode 54), de 6 de dezembro de 2026.

## Estado da importação

O arquivo original `AURA-OS-1.42.0-Projeto.zip` contém 250 arquivos. O código-fonte ainda não foi importado. O ZIP foi verificado quanto à integridade CRC.

SHA-256: `f033f20b924beddd35c0e685f61b2666ca983ae578ecad42e3497ae04809633e`.

## Próximas etapas

1. Enviar o ZIP original à raiz do repositório pelo GitHub (Add file > Upload files).
2. Extrair seu conteúdo na raiz, mantendo a estrutura de pastas e licenças. Não versionar credenciais, chaves de assinatura ou arquivos de configuração local.
3. Conferir `build.gradle`, `AndroidManifest.xml`, `src/`, `res/`, `assets/`, `native-libs/`, `libs/` e `tests/`.
4. Executar os testes e a compilação pelo workflow original `.github/workflows/build-apk.yml` após a importação.

## Desenvolvimento

Android SDK 35, Java 17 para o Gradle, minSdk 26. O projeto usa bibliotecas nativas arm64 e recursos de interface Liquid Glass. Não publicar chaves de API nem keystores. O build e os testes ainda não foram executados nesta importação.
