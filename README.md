# AURA OS 1.42.0 — Final Visual

Launcher Android com interface Liquid Glass, widgets e assistente Jarvis.

## Código aberto e contribuições

O código original do projeto sobre o qual seus titulares têm direitos é disponibilizado sob Apache-2.0. Você pode estudar, modificar, redistribuir e contribuir por fork e pull request, respeitando a licença. Componentes de terceiros mantêm suas próprias licenças e atribuições; consulte `assets/licenses/`, `assets/jarvis-voice/licenses/` e `third-party/`. A inclusão dessas notas não substitui a conferência de direitos de redistribuição de cada componente ou recurso gráfico. Não publique credenciais ou chaves.

## APK e compilação

Requisitos: JDK 17, Android SDK 35, build-tools 35.0.0; APK com bibliotecas ARM64 e minSdk 26. Execute `bash tests/run-smart-tests.sh` e `bash build-apk.sh` com `ANDROID_SDK_ROOT` configurado. O workflow `.github/workflows/build-apk.yml` permite compilar no GitHub Actions e baixar o artefato Aurora-Launcher-APK.

O APK gerado é de teste, com assinatura local; sem chave persistente, compilações diferentes podem exigir desinstalação da anterior, com risco de perda de dados. Faça backup antes. APK desta revisão ainda não compilado nem testado em aparelho.

## Estado dos testes

Testes JVM executados: 46 testes do cérebro local e 49 testes smart passaram, além de verificações de animação, vidro e widgets. A simulação de conversa registrou 1/14 no modo busca padrão, 7/14 no modo busca factual e 14/14 no modo resposta direta; precisa de revisão. Compilação Android e testes em aparelho permanecem pendentes.
