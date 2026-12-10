# AURA OS 1.15.0 — animações e vidro

- Expressive Launcher (MIT, kotlalipopus): adaptação Java do mecanismo de
  LaunchPortal.kt. Física de mola, distância da refração visual do cartão,
  fase de abertura, fechamento e retorno. A transição desenha uma representação
  local antes e depois da atividade Android. A animação efetiva das janelas
  de outros apps continua sujeita ao sistema.
- OpenLiquidLauncher v1.16.0 (Apache-2.0, LinuxKernel44): adaptação da geometria
  de abertura/fechamento da pasta (350/300 ms), recuo do plano de fundo e
  níveis de qualidade. A lente AGSL usa a ideia de signed distance e mapeamento
  circular presente no AndroidLiquidGlass de Kyant (Apache-2.0).
- Liquidy (janhurn9400, GPL-3.0): referência de comportamento e aparência
  para navegação Home/Hoje/Biblioteca, agrupamento visual e contadores de
  notificações. Implementação própria Java, sem incluir código GPL do Liquidy.
- Os textos das licenças MIT e Apache dos componentes adaptados ficam em
  assets/licenses.

## Controles
Ao abrir/voltar: Personalizar > Grade, ícones e widgets > Expressive · ícone e janela.
Qualidade e refração: no mesmo menu, escolha um dos cinco níveis e ajuste desfoque,
altura da lente e refração. Máxima habilita dispersão e expansão da pasta.
Em dispositivos abaixo de Android 13 ou sem renderização por hardware, o vidro
utiliza a textura/fallback compatível. Reduzir movimento respeita a preferência
do launcher e a configuração de animações Android.
Notificações: acesso concedido pelo próprio Android, contagem local e agrupamento
no painel do launcher. Não há uma janela global sobre outros aplicativos nem
permissões novas.

Referências:
https://github.com/kotlalipopus/Expressive-launcher
https://github.com/LinuxKernel44/OpenLiquidLauncher/tree/v1.16.0
https://github.com/janhurn9400/liquidy
