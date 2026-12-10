# AURA OS 1.42.3 — Jarvis Shortcut

A versão 1.42.3 adiciona a cápsula Jarvis ao lado de Pesquisar acima da dock no modo minimalista. Um toque abre o painel existente; a proteção de tela bloqueada permanece. No modo completo, o atalho Jarvis fica imediatamente após a busca inferior. A configuração de busca no topo continua disponível. Validação visual em aparelho pendente.

Launcher Android com interface Liquid Glass, widgets e assistente Jarvis.

A versão 1.42.2 adiciona opções de inferência remota GPT-OSS 120B e Qwen 3.8 27B, além de downloads locais opcionais SmolLM2 360M e Qwen3 0.6B. Consulte [JARVIS-CLOUD.md](JARVIS-CLOUD.md) para requisitos, privacidade e limitações.

## Código aberto e contribuições

O código original do projeto sobre o qual seus titulares têm direitos é disponibilizado sob Apache-2.0. Você pode estudar, modificar, redistribuir e contribuir por fork e pull request, respeitando a licença. Componentes de terceiros mantêm suas próprias licenças e atribuições; consulte `assets/licenses/`, `assets/jarvis-voice/licenses/` e `third-party/`. A inclusão dessas notas não substitui a conferência de direitos de redistribuição de cada componente ou recurso gráfico. Não publique credenciais ou chaves.

## APK e compilação

Requisitos: JDK 17, Android SDK 35, build-tools 35.0.0; APK com bibliotecas ARM64 e minSdk 26. Execute `bash tests/run-smart-tests.sh` e `bash build-apk.sh` com `ANDROID_SDK_ROOT` configurado. O workflow `.github/workflows/build-apk.yml` permite compilar no GitHub Actions e baixar o artefato Aurora-Launcher-APK.

O APK gerado é de teste, com assinatura local; sem chave persistente, compilações diferentes podem exigir desinstalação da anterior, com risco de perda de dados. Faça backup antes. O APK desta revisão deve ser validado na execução do GitHub Actions correspondente; testes em aparelho ainda não realizados.

## Estado dos testes

Testes JVM executados: 46 testes do cérebro local e 49 testes smart passaram, além de verificações de animação, vidro e widgets. A simulação de conversa registrou 1/14 no modo busca padrão, 7/14 no modo busca factual e 14/14 no modo resposta direta; precisa de revisão. A revisão 1.42.2 passou pelos 18 testes de catálogo cloud e 13 de catálogo e integridade local. A compilação Android deve ser conferida no CI; conexão real aos provedores e testes em aparelho permanecem pendentes.
