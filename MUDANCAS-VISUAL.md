# AURA OS 1.42.0 — Mudanças visuais Liquid Glass (módulo integrado)

Este pacote é o **projeto completo 1.42.0** com o aprimoramento visual Liquid Glass
já integrado. Nada além dos arquivos listados abaixo foi alterado: navegação,
animações de transição e Jarvis permanecem exatamente como na versão original.

## Arquivos alterados em relação ao original

| Arquivo | Situação | Resumo |
| --- | --- | --- |
| `src/com/aurora/launcher/GlassTuning.java` | NOVO | Níveis adaptativos de qualidade (1–4) por RAM do dispositivo, com degradação em economia de energia. Lógica pura, testável sem Android. |
| `src/com/aurora/launcher/LiquidSurface.java` | MODIFICADO | Especular reativo ao toque, transparência dinâmica sob pressão, distorção óptica no fallback sem RuntimeShader, gate/escala pelo GlassTuning. |
| `tests/GlassTuningTest.java` | NOVO | 44 verificações locais dos níveis adaptativos (inclui o percurso do Galaxy A15 4G). |
| `tests/run-smart-tests.sh` | MODIFICADO | Compila `GlassTuning` e executa `GlassTuningTest` na suíte. |

## Efeitos implementados (todos visuais)

1. **Refração** — mantida no caminho `LensApi` (RuntimeShader/AGSL, API 33+) e
   agora com piso garantido (nível mínimo 6) em qualquer classe de aparelho.
2. **Brilho especular** — especular radial no ponto de contato do dedo, com
   subida suave e decaimento rápido; reforço da borda luminosa proporcional
   ao toque (`touchBoost` por perfil: dock 10%, padrão 16%, menus/controles 22%).
3. **Bordas luminosas** — o `rim` ganha reforço reativo e o ângulo da luz enviado
   ao shader já inclui o deslocamento do toque.
4. **Transparência dinâmica** — sob o dedo o véu central clareia até 30%
   (o vidro "cede" e revela o papel de parede), mantendo legibilidade; trava de
   alfa (0–255) no `Veil` contra estouro.
5. **Distorção óptica** — em aparelhos sem RuntimeShader (API < 33), a lente
   aplica encolhimento radial (até 4,5%) na matriz do BitmapShader.
6. **Reflexos reativos ao toque** — via canal `GlassMotion` já existente
   (sem novos listeners ou permissões): a luz da borda gira em direção ao dedo.

## Qualidade adaptativa (Galaxy A15 4G como referência)

- Nível derivado de `ActivityManager.getMemoryInfo().totalMem`, respeitando o
  teto do usuário (`liquidQuality`, Estúdio → Vidro → Qualidade).
- A15 4G (4 GB): **nível 3 (Alto)** — refração, especular e bordas completos;
  dispersão cromática ativa (exige nível ≥ 3).
- Economia de energia: cai 2 níveis, nunca abaixo de 1 — o vidro não desliga.
- O nível escala blur (piso 2 dp), refração (piso 6), banda de borda e dispersão.

## Validação executada neste ambiente

- `bash tests/run-smart-tests.sh` — 16/16 suites: óptica 6396, fluidez 30988,
  empacotamento 151879, curva 305, catálogo 1031 + **44 novas do vidro**.
- Sintaxe Java validada por parser em todos os arquivos alterados.

## Limitações (informadas com clareza)

- **Build Android não executado aqui**: este ambiente não tem o Android SDK
  (`ANDROID_SDK_ROOT` ausente). Para gerar o APK, rode `./build-apk.sh` (ou
  `./gradlew assembleRelease`) em uma máquina com o SDK 35 configurado.
- **Teste no aparelho real pendente**: os efeitos visuais devem ser conferidos
  no Galaxy A15 4G; os testes locais não substituem essa validação.
- A versão do app não mudou (continua 1.42.0 / versionCode 54), conforme acordado.
