# AURA OS 1.42.0 — Relatório técnico: movimento com física de mola

**Estado:** código alterado e verificado só em partes. NÃO foi compilado com o Android SDK, NÃO foi instalado e NÃO foi testado em aparelho (Galaxy A15 ou outro). Veja a seção 5.

## 1. O que o código já fazia (não alterado)
| Arquivo | Situação |
|---|---|
| ScreenMotion (transições de tela) | Já usa mola de passo fechado (FlowMath.State), velocidade do gesto e reversão. Mantido. |
| AppLaunchPortal / PortalPhysics (abrir/fechar app) | Já usa mola, `turnToward` preserva velocidade e é reversível. Mantido. |
| FolderMotionDialog (pastas) | Já usa mola com redirecionamento. Mantido. |
| Shaders / Liquid Glass | **Nenhum arquivo tocado** (LiquidSurface, Glass*, DockGlass, GlassTextureCache, etc.). |

## 2. Lacunas encontradas (movimento por tempo fixo)
- **PanelMotion** (EditSheet, LockStyle e painéis em diálogo): abrir 330 ms, fechar 215 ms e voltar 285 ms em ValueAnimator. A velocidade do dedo ao soltar era ignorada; fechar no meio da abertura recomeçava sem velocidade; não dava para segurar o painel durante a animação.
- **WidgetStack** (pilha de widgets): ao soltar usava DecelerateInterpolator com duração pela distância, sem velocidade.
- **Press** (toque nos ícones/botões): animação por tempo; ao soltar no meio, a velocidade se perdia.

## 3. Alterações (7 arquivos modificados, 3 novos, 1 teste)
| Arquivo | O que mudou |
|---|---|
| `SpringTrack.java` (novo, sem Android) | Mola 1D sobre FlowMath.State. `retarget()` troca o alvo mantendo posição e velocidade. Opção `stopAtTarget` (não passa do alvo). |
| `SpringRunner.java` (novo) | Executa um SpringTrack no Choreographer. `stop()` congela e preserva a velocidade. Limite de segurança de tempo. |
| `PanelMotion.java` | Abrir, fechar, voltar ao lugar e arremesso por gesto em mola. Fechar durante a abertura inverte com a velocidade atual. Tocar na alça segura o painel em qualquer fase (também num fechamento sem ação pendente, que é revertido). Duração do arremesso depende da velocidade do dedo. API pública inalterada. |
| `WidgetStack.java` | Ao soltar, mola com a velocidade do dedo; novo toque durante a mola continua de onde o cartão está (já existia, agora com velocidade zerada corretamente). |
| `Press.java` | Escala por mola: afundar ~85 ms sem ultrapassar; voltar com a mesma curva/overshoot do perfil escolhido (Suave/Equilibrado/Rápido). Mantém velocidade se o dedo muda de direção. |
| `GlassSegments.java` | O indicador do seletor segmentado (já arrastado pelo dedo) agora assenta com mola: ao soltar leva a velocidade do dedo e, se você tocar de novo durante o movimento, redireciona sem salto. Nenhum shader envolvido. |
| `ViewSpring.java` (novo) | Leva translationX/Y de um View até o alvo com mola, partindo da posição atual e de uma velocidade inicial em px/s; `cancel()` devolve o controle. |
| `MainActivity.java` | Só o retorno do overscroll elástico entre páginas: ao soltar, a mola leva a velocidade horizontal do dedo (o `tracker` já existia). Se a página não está deslocada, nada anima (igual a antes). |
| `AppMenu.java` | Só soltar o cartão após arrastar a barra superior: translationY volta por mola com a velocidade do dedo (novo `VelocityTracker`); alfa e escala seguem como antes. |
| `Spring.java` | Dois getters (`decay()`, `turns()`) para reaproveitar os parâmetros do perfil. |
| `tests/SpringTrackTest.java` | Testes em JVM da física. |

## 4. Mudanças de comportamento que você deve saber
1. **Aparência final igual:** mesmos estados inicial/final, mesmos mapeamentos de escala/alfa/deslocamento. Abertura do painel usa a mesma resposta (overshoot ~11%).
2. **Configurações de mola agora valem para painéis:** `springStiffness` e `springDamping` (já usadas em ScreenMotion) passam a afetar PanelMotion e WidgetStack. Com os valores padrão (100) o resultado é o mesmo de antes.
3. **Opacidade no arraste:** idêntica até 55% da altura; acima disso o painel continua a esmaecer até 0 (antes parava em 45% até soltar), para que o arremesso e a reversão fiquem contínuos.
4. **Fechar por gesto:** duração agora varia com a velocidade (≈180 ms em repouso; mais rápido num arremesso).
5. **Amortecimento "crítico" = 1,02** (não 1,00): evita um ramo numericamente instável do solver; sem diferença visual.

## 5. Verificações
**Feitas:**
- `SpringTrackTest` (1899 checagens, JVM): sem overshoot no caso crítico em 30–144 Hz; independência da taxa de quadros; continuidade de velocidade ao redirecionar; `stopAtTarget`; equivalência com `FlowMath.response` (tol. 0,01); entradas inválidas (dt NaN/negativo/enorme, velocidade extrema).
- `FlowMathTest` original continua passando (30988 checagens) e a suíte `tests/run-local-tests.sh` (46 testes do Jarvis) também.
- O patch aplica limpo sobre uma cópia limpa do ZIP original.
- Checagem de sintaxe/tipos de PanelMotion, Press, WidgetStack, SpringTrack e SpringRunner contra **stubs**; ViewSpring também; no GlassSegments, só do trecho alterado. **MainActivity e AppMenu NÃO passaram por checagem de tipos** (dependem de centenas de classes Android): as edições são pequenas e foram só revisadas à mão (extraído para um arquivo de teste, pois o arquivo inteiro exigiria stubs demais) de Android escritos por mim. Isso NÃO é compilação real: os stubs seguem minha memória da API e podem divergir da real.

**NÃO feitas (precisam do seu aparelho/SDK):**
- Compilação real e build do APK; instalação.
- Teste visual de abertura/fechamento, arrasto, interrupção e reversão nos painéis, pilha de widgets e toque nos ícones.
- Desempenho/frames no Galaxy A15 4G (4 GB), TalkBack, modo "reduzir movimento" e animações do sistema desativadas (os caminhos foram preservados no código, mas não rodados).
- Interação com os shaders Liquid Glass durante o arraste (GlassMotion.touch foi mantido como estava).

## 6. Não migrado de propósito
Efeitos de entrada de uma só vez, sem gesto, que já usam curva de mola e definem explicitamente o valor inicial (`MainActivity` entradas de página/home e retorno do ícone, `AppMenu` abertura do cartão, `Gate` teclado, `Notifications` entrada de cartões). Por começarem sempre de um valor fixo, trocar por mola física não muda o que se vê e só aumentaria o risco em arquivos centrais. Se quiser mesmo assim, é mecânico com `ViewSpring`/`SpringRunner`.

## 7. Integração
```
cd AURA-OS-1_42_0-Projeto
git checkout -b feature/motion-spring
# O ZIP "Projeto-animacoes" já traz tudo aplicado. Para aplicar o patch sobre o original:
patch -p1 < aura-1.42.0-motion-spring.patch
bash build-apk.sh                                # compila todo src/ automaticamente
# teste de física (JVM):
java -m jdk.compiler/com.sun.tools.javac.Main -d /tmp/c src/com/aurora/launcher/FlowMath.java src/com/aurora/launcher/SpringTrack.java tests/SpringTrackTest.java && java -cp /tmp/c com.aurora.launcher.SpringTrackTest
```
Reversão: `git checkout main` (a versão original não é modificada).
