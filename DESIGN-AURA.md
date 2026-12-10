# AURA OS 1.14.0 — redesign

Referência visual: [Folio Launcher, McCal-Codes](https://github.com/McCal-Codes/folio)
(MIT; screenshots e README consultados). Implementação Java original sobre o
AURA OS 1.13.0 treinado, com os recursos gráficos já existentes no AURA;
nenhum screenshot ou ícone do Folio é distribuído.

- Home: relógio e data em cartões separados, barra de status lateral,
  dock vertical, busca, biblioteca, tela Hoje e Jarvis.
- Telas menores ou baixas: dock inferior automático. O menu Personalizar
  permite selecionar o dock inferior manualmente.
- Vidro com contorno discreto e paleta azul-acinzentada; busca com grade
  de sugestões, ajustes escuros, controles e widgets atualizados.
- Tela Hoje acessível pelo botão de calendário ou deslizando para a direita
  na primeira página. Para voltar, deslize para a esquerda ou toque em Voltar.
- O papel de parede padrão de instalações sem tema definido é o existente
  Aurora Boreal; escolhas anteriores continuam sendo lidas das preferências.
- As operações de IA, memória, permissões e rotinas de abertura de apps
  continuam no código existente.

A assinatura de teste é a mesma do APK 1.13.0 Treinado Teste. O certificado
de versões anteriores ao pacote Treinado Teste não está disponível neste ambiente.

## AURA OS 1.20.0 — Spatial

A atualização continua a versão 1.19.1 (IconShape). O README público do
VoidLauncher foi estudado como referência de funcionalidades e materiais
visuais: https://github.com/Navoto01/VoidLauncher/blob/main/README.md .
O próprio README descreve o VoidLauncher como software proprietário.
A implementação desta atualização usa código original do AURA e os
componentes MIT/Apache anteriormente integrados, com suas licenças existentes.

### Recursos adicionados

- **Curvatura contínua**: curva quíntica com tangentes e aceleração normal
  nula nas extremidades, aproximada por segmentos cúbicos. A forma dos ícones
  parte de 27% e pode variar de 18% a 38%. Cartões usam cantos de 20 dp,
  limitados pelo tamanho efetivo. O recorte adaptativo preserva proporções.
- **Grade**: 3 a 5 colunas, 2 a 5 fileiras, margens e espaçamentos variáveis,
  escala dos ícones. Cartões de vários tamanhos são encaixados em páginas
  com ocupação de células, sem colisões. A edição permite seleção, movimento
  em grupo e criação de pastas com os atalhos selecionados.
- **Edição**: mantenha o toque no fundo e escolha Editar aplicativos.
  Toque em um app e em Redimensionar no espaço, então arraste uma alça
  para ajustar a largura e altura. A prévia acompanha o arraste; a grade
  recalcula a posição ao soltar. Também há um seletor de tamanhos acessível.
  No modo Selecionar, marque apps em várias páginas, arraste o grupo sobre
  outro app ou escolha Criar pasta / Mover para outra página. A nova pasta
  recebe os atalhos escolhidos e os atalhos Home permanecem disponíveis.
- **Dock**: margem, altura, padding, tamanho dos ícones, nomes, vidro
  opcional e tonalidade baseada no wallpaper. A barra de edição oferece
  Papéis, Grade, Widgets e Ajustes; editar atalhos do Dock continua
  disponível pelo toque longo no Dock normal.
- **Liquid Glass**: amostragem de luminosidade em uma grade 8 × 8 por bitmap,
  cor adaptativa, intensidade de saturação e dispersão cromática configuráveis
  no shader AGSL em dispositivos compatíveis. A qualidade mínima usa o
  material compatível; o fallback existe para telas sem AGSL.
- **Animações**: rigidez, amortecimento e velocidade de pastas configuráveis.
  Animações reversíveis seguem o motor anterior. Cartões mantêm proporção
  visual na transição local.
- **Biblioteca e busca**: categorias expansíveis existentes, opção de lista
  alfabética, índice clicável A–Z, colunas configuráveis, teclado opcional
  e busca web pelo navegador escolhido (Google, DuckDuckGo ou Brave).
  A busca rápida pode ficar no topo da Home.
- **Gestos**: ações de deslize, opção de duplo toque em área vazia para
  bloqueio visual do AURA, pinça e retorno elástico configuráveis.
- **Estúdio espacial**: movimento em duas camadas, com sensor de gravidade
  (acelerômetro como alternativa), filtragem e limite de frequência. O
  usuário pode importar um PNG transparente separado para Home e bloqueio.
  Intensidade, ampliação e separação são configuráveis; chuva visual
  opcional. Sensores e partículas param fora das telas elegíveis, quando
  a janela perde foco, na economia de energia e quando movimento reduzido
  está ativo.
- **Clima**: opt-in pela seleção de uma cidade, consultada no Open-Meteo.
  Atualiza no launcher em primeiro plano, com validade de 30 minutos e
  espera entre tentativas. Não solicita GPS. O cartão apresenta horário
  da leitura e identificação da fonte. Docs:
  https://open-meteo.com/en/docs
  https://open-meteo.com/en/docs/geocoding-api
- **Widgets**: galeria com imagem de prévia fornecida pelo aplicativo
  (quando disponível) e seletor Android como alternativa. O Android
  autoriza vinculação e configuração de widgets. Opção de retirar margens.
- **Ícones**: suporte a pacotes instalados que declaram appfilter.xml.
  O ícone do aplicativo é usado quando o pacote não oferece uma arte.
- **Bloqueio**: escolha de atalhos esquerdo e direito; o gate existente
  continua a autenticar antes de abrir ou editar. Pastas podem solicitar
  a mesma autenticação do AURA; os aplicativos continuam acessíveis na
  biblioteca. A proteção é local ao launcher.
- **Diagnóstico**: medidas em dp/dpi, estado de economia de energia e
  estimativa da cadência dos callbacks da janela durante 2 segundos.
  Grade de guias opcional durante edição. Sem modificar DPI do sistema.
- **Backup**: o formato JSON anterior continua válido e ganha preferências
  de aparência, gestos, ícones e tamanhos de cartões. Credenciais, arquivos
  de imagem, dados de clima e autorizações de widgets ficam no dispositivo.
- **Ajustes**: abrir Ajustes > Estúdio AURA para acessar os oito grupos de
  configuração. Há fundo AMOLED opcional para ajustes, biblioteca e busca
  e uma tela Sobre com a versão instalada.

### Escopo e validação

A geração de profundidade por IA a partir de uma única foto, perfis de trabalho
separados, cofre de apps ocultos, temas claros completos, previsão por GPS,
overrides globais de DPI e atualização OTA não estão implementados nesta versão.
As proteções e permissões originais continuam sob controle do Android.
A galeria de widgets mostra os recursos de prévia fornecidos pelos apps. O
diagnóstico estima a entrega de callbacks da interface, e não uma medição
global do FPS de todos os apps.

O APK foi compilado com Android SDK 35 e assinado. Os testes Java verificam
360 cenários aleatórios de encaixe e reordenação, geometria da curva e
reversão de mola. A validação em um aparelho real ainda é necessária para
GPU, sensores, gestos, widgets e integração com o serviço meteorológico.

A versão de teste mantém o identificador e assinatura da 1.19.1-Teste.
A atualização direta da versão antiga original depende da chave
de assinatura original correspondente. Não é necessário remover o AURA
original para instalar/testar esta versão. O painel de volume descartado
na 1.19.0 anterior não integra esta versão.

## 1.21.0 Optics — integração de referências

Evolução incremental da 1.20.0 Spatial, em Java nativo e com as permissões
já existentes. Não inclui o painel de volume anteriormente descartado.

- Vitreo (MIT): https://github.com/sproffes/vitreo-launcher
  Inspirou a separação dos materiais, difusão do papel de parede com cache
  limitado, amostragem alinhada à posição real da superfície, refração de
  queda suave e transições interrompíveis. A implementação do AURA é própria.
- AppLocker (MIT): https://github.com/Ryasnoy/AppLocker
  Referência para a apresentação dos estados de criação, confirmação e
  validação de PIN. Melhoramos contraste, legibilidade e adaptação dos pontos
  do PIN; mantemos autenticação, limitação de tentativas e proteção de janela
  existentes. Não transpomos Swift, nem criamos um cofre de ocultação ou
  substituímos a autenticação do Android.
- Apple-design: https://github.com/bowen31337/apple-design
  Princípios de hierarquia tipográfica, materiais e controles unificados,
  implementados com fontes e widgets nativos, sem copiar arquivos ou fontes.
  A referência não apresentou licença de reutilização de código na consulta.
- Tópico Liquid Glass: https://github.com/topics/liquid-glass-effect
  Referências selecionadas: https://github.com/shayann07/liquidglass ,
  https://github.com/iyinchao/liquid-glass-studio e
  https://github.com/huozhi/vaso . O estudo inspirou reflexão direcional,
  transição com seguimento do dedo, ajuste de força da lente e prévias ao vivo.
  Não são dependências do APK: implementações web ficam fora do produto.
- VoidLauncher: https://github.com/Navoto01/VoidLauncher
  Retemos a base espacial da 1.20.0; acrescentamos material Âmbar HUD,
  escurecimento configurável, cápsula de avisos reposicionável e ajustes
  individuais de ícones e proporções da biblioteca. Usamos princípios
  documentados publicamente, não código ou recursos proprietários.

### Novidades do motor

- Quatro materiais em Ajustes > Estúdio AURA > Motor Liquid Glass:
  Fluido, Fumê clássico, Sólido e Âmbar HUD.
- Ângulo/intensidade da luz e redução de transparência. Prévia com o mesmo
  desenho do motor, antes de salvar.
- Difusão limitada a texturas de até 240 px e três variantes por imagem;
  refração AGSL em hardware compatível, fallback sem shader, perfil de
  economia de energia. Taper quíntico e região central estável.
- Dock com um contorno luminoso principal; seleção arrastável em controles,
  cancelamento fora da faixa e navegação acessível. Pastas e painéis usam
  continuidade de progresso e resistência elástica; animações respeitam
  a opção de movimento reduzido.
- Ícones preservam a identificação dos apps. Toque longo permite definir
  aparência original, monocromática, âmbar ou seguir a aparência geral.
- Biblioteca com proporções adaptáveis. As preferências portáteis novas
  integram o backup de layout, sem exportar segredos ou credenciais.

### Verificações e limites

Compilação SDK 35 e assinatura APK v2/v3. Testes JVM da geometria,
empacotamento, refração, filtros de difusão, mola e aprendizado são testes
numéricos/automatizados, não medições de FPS ou testes de GPU. A aparência,
fluidez, sensores e integração com apps reais ainda requerem teste no
dispositivo. A compatibilidade para atualização é garantida apenas para
pacotes com o mesmo identificador e certificado de assinatura.

## 1.22.0 Prism — estudo de referências

Triagem de 300 repositórios públicos distintos por descrição e metadados,
selecionados dos resultados de buscas do GitHub sobre launchers, vidro,
lockscreen, menus, painéis, design iOS e animação Android. A planilha
AURA-Pesquisa-300-Referencias.csv é o registro da triagem, não uma afirmação
de execução, inspeção integral do código ou compatibilidade de 300 apps.
As categorias são consultas de descoberta, e alguns resultados são apenas
componentes de interface ou conceitos multiplataforma.

Leitura adicional dos READMEs de:
- jrpie/launcher e tanujnotes/Olauncher: foco e simplicidade visual;
- LawnchairLauncher/lawnchair e MM2-0/Kvaesitso: personalização e busca;
- Kyant0/AndroidLiquidGlass e naughtyduk/liquidGL: materiais e refração;
- skydoves/PowerMenu, saket/cascade e instea/react-native-popup-menu:
  menus responsivos, animações e hierarquia de ações;
- lgvalle/Material-Animations e skydoves/TransformationLayout: continuidade
  visual e transições; aritraroy/PinLockView: legibilidade e personalização
  de interfaces de PIN (sem alterações na autenticação do AURA).

Não foram importados códigos, marcas, fontes proprietárias nem dependências
desses projetos nesta atualização. O AURA continua com identidade própria.

Implementações novas:
- Painéis compartilhados em três materiais: Cristal, Grafite e Azul,
  aplicados à central de controles, menu contextual, edição e diálogos.
  Respeitam redução de transparência.
- Menus contextuais com agrupamento visual, divisores, dimensionamento
  conforme o conteúdo e feedback de pressão.
- Relógio de bloqueio com acabamento Cristal, Sólido colorido ou Contorno.
  Prévia do editor atualiza fonte, peso, alinhamento, posição, segundos e
  formato de horário; data abreviada opcional e controle de altura.
- Dock com curvatura regulável de 26 a 50% da menor dimensão e prévia.
- Feedback de pressão nos atalhos, widgets interativos e controles.
- Backup inclui opções novas e limites numéricos de posição e alinhamento.

Mantidos o pacote e o certificado da 1.21.0 Teste. Não adicionadas novas
permissões, nem substituída autenticação do Android. Sem painel de volume
global. Compilação, assinatura e testes numéricos realizados; não houve
execução em dispositivo real. O CSV contém descrições públicas resumidas
e truncadas; não é uma lista de recomendações para instalação.

## 1.23.0 Flow — 40 referências de animação iOS

Foram recuperados os READMEs de 40 repositórios públicos únicos e consultadas
as descrições e passagens sobre animação; a tabela CSV registra os links.
Categorias da consulta: 12 molas, 11 transições, 8 gestos e 9 microinterações.
Não são 40 bibliotecas importadas nem 40 animações distintas no AURA.

Referências de destaque:
- https://developer.apple.com/design/human-interface-guidelines/motion
  (movimento breve, opção de reduzir, feedback associado ao gesto).
- https://github.com/jtrivedi/Wave e https://github.com/b3ll/Motion
  (redirecionamento de alvo e física durante interrupções).
- https://github.com/GetStream/swiftui-spring-animations
  (rigidez, amortecimento e velocidade inicial).
- https://github.com/Touchwonders/Transition e https://github.com/marmelroy/Interpolate
  (transições interrompíveis com progressão interativa).
- https://github.com/timdonnelly/Advance e https://github.com/MacPaw/CocoaSprings
  (modelos de mola).
- https://github.com/Ramotion/expanding-collection e https://github.com/Ramotion/animated-tab-bar
  (continuidade entre cartões e feedback de seleção).
- https://github.com/noppefoxwolf/MergeableView (conceito de manipulação do vidro),
  https://github.com/PavelAndreev13/AwesomeSwipeActions (deslize e redução de movimento).
- https://github.com/MengTo/Spring (curvas de microinteração configuráveis).

A implementação é Java nativo, própria, sem importar bibliotecas Swift.
Preservadas as atribuições e licenças de motores anteriores.

Mudanças:
- FlowMath resolve o oscilador amortecido de maneira analítica, cobrindo
  regimes subcrítico, crítico e supercrítico, evitando drift de Euler.
- Portal dos apps e pastas utilizam a solução física por frame, e reversão
  do portal mantém posição e redireciona velocidade. O launcher não controla
  a animação interna de terceiros ou gestos globais do Android.
- ScreenMotion mantém posição e velocidade ao alternar o alvo. Voltar
  reverte a transição visível elegível, sem desativar o bloqueio.
- Gesto de navegação usa projeção limitada da velocidade; toques,
  segmentos, menus, diálogos e páginas compartilham perfis e curvas.
- Perfil Suave/Equilibrado/Rápido em Estúdio AURA > Física e desempenho,
  com botão de prévia e persistência no backup.
- Curva de resposta normalizada com derivada suavizada perto dos limites.
- Mantidos perfis de vidro, controle de movimento reduzido e layout.

Validação: 30.988 verificações adicionais da matemática, em cinco cadências
simuladas e combinações de rigidez/amortecimento, além dos testes anteriores.
Não se trata de medição de FPS nem de inspeção visual em dispositivo real.
Pacote de teste mantém identificador e assinatura das versões 1.21 e 1.22.

## 1.24.0 Spectrum — icon packs e recursos locais

Pesquisa: 400 repositórios públicos únicos, com licença declarada nos
metadados, consultados por temas de icon packs, componentes, widgets,
busca, atalhos, vidro, launchers e animações. A triagem não implica
auditoria de todas as licenças de recursos de terceiros, nem inspeção
integral do código de 400 projetos. O GitHub retornou HTTP 403 em parte
das consultas posteriores. Foram recuperados 48 READMEs novos entre os
400 itens finais e aproveitado um README documentado no estudo anterior.
A planilha registra a diferença entre consulta de metadados e README.

Referências selecionadas:
- https://github.com/SysAdminDoc/iOSIconPack — catálogo de múltiplas eras
  de ícones, mapeamento por aplicativo e integração a launchers Android.
  Não foram copiados seus desenhos de marcas ou ícones da Apple.
- https://github.com/tabler/tabler-icons — 35 pictogramas de função
  vetoriais, efetivamente integrados sob licença MIT; licença integral
  e identificação do commit/arquivos de origem em assets/licenses.
- https://github.com/ionic-team/ionicons , https://github.com/akveo/eva-icons ,
  https://github.com/mirrorkeydev/Appstract — famílias coerentes de símbolos.
- https://github.com/ontola/searchlauncher e https://github.com/mark99i/AppSearcher
  — pesquisa direta, ranqueamento, acesso a ações e sugestões.
- https://github.com/markusfisch/PieLauncher e https://github.com/finnmglas/Launcher
  — acesso rápido por gestos e atalhos.
- https://github.com/matboehmer/appkicker e
  https://github.com/jordansinger/SwiftUI-Kit — organização de widgets
  e componentes.
- https://github.com/shuding/liquid-glass — princípios de efeitos visuais;
  mantemos o motor Android nativo existente em vez de adicionar runtime web.

### Implementação

- AURA Clássico 16 e AURA Cristal 27 são dois acabamentos originais do
  launcher, não os icon packs oficiais da Apple. 35 recursos Tabler
  adaptados, 68 nomes exatos de pacotes Android mapeados. Não se trata
  de 68 desenhos de marcas. O segundo acabamento simula vidro por borda,
  brilho e gradiente no ícone; a refração de wallpaper continua no motor
  LiquidSurface dos painéis.
- Seletor integrado ao suporte de pacotes externos existente; prévia
  visual de cada um dos dois packs. Ícones de apps não mapeados conservam
  sua arte. Moldura adicional opcional. Seleção individual por app.
- AppMenu consulta até quatro atalhos publicados pelo próprio aplicativo
  por LauncherApps, apenas quando Android concede ao launcher a função
  e a autenticação do AURA permite. Sem nova permissão de sistema.
- Página Hoje inclui cartão de bateria, atualizações via broadcast do
  Android e seis ações rápidas (temporizadores, alarmes, calculadora,
  câmera, downloads e bateria). Widget adicional na Home é opcional.
- Busca local com ranqueamento de correspondências e ação do teclado,
  expressões aritméticas com precedência/parênteses, porcentagem como
  fração, unidades de tempo/massa/comprimento/temperatura/armazenamento
  decimal/volume, cópia explícita de resultado e ações locais.
- Per-app settings, estilo de ícones e novos toggles incorporados ao
  backup. Preservadas as funções de Jarvis e proteção existente.

Validação: 1.031 verificações adicionais de cálculo e mapeamento de pacote
aprovadas. Build Android SDK 35 e assinatura atualizável sobre Flow Teste.
Não houve teste visual, consumo de bateria ou execução de shortcuts em
um dispositivo Android real. A disponibilidade dos atalhos e ações
depende dos aplicativos e permissões normais do sistema.

## 1.25.0 Photon

Base Spectrum recuperada. Inspirado nas referências catalogadas no CSV
dos 100 projetos: reflexão de borda direcional aproximada, ponderação
progressiva do desfoque na faixa da lente e controles Photon, mantendo
o shader SDF e fallback anteriores. Implementação própria, sem importar
100 bibliotecas. O desfoque progressivo atua no caminho de amostragem
do shader quando a textura não está previamente desfocada. Não é uma
simulação física completa de Fresnel nem um efeito sobre aplicativos
externos. A versão de teste separada é assinada com nova chave; não
substitui a instalação Spectrum. A chave antiga não estava disponível.

## 1.26.0 Lumen

Consulta de 250 repositórios distintos com licença SPDX declarada: 100 design iOS, 100 óptica Liquid Glass e 50 referências de bloqueio (18 mencionam tela de bloqueio; 32 componentes complementares como widgets e atividades). O CSV registra metadados públicos. Não houve auditoria integral de todos os códigos. O design é implementação própria.

- Bloqueio redesenhado com barra de estado, relógio empilhado opcional, área rolável adaptativa, cartões de bateria e alarme, atalhos e acesso autenticado às notificações.
- Material compartilhado com ampliação discreta da lente, dispersão suavizada e reflexão especular adicional no perfil de alta qualidade. Android antigo e economia de energia mantêm fallback anterior.
- Dock com centro mais transparente e contorno luminoso.
- Preferências de relógio e óptica incluídas no backup.
- Proteção visual existente e autenticação Android preservadas.
- Shader real e aparência em hardware ainda precisam de teste no dispositivo.

## 1.27.0 Maré
Versão experimental: widgets junto aos atalhos com posição configurável, sobreposição parcial do recorte PNG espacial dentro do relógio, ajustes de dispersão e limite de deslocamento da lente compartilhada. O efeito de profundidade requer o primeiro plano PNG e o modo espacial ativo. A assinatura de teste foi gerada novamente porque a chave anterior não estava no pacote restaurado. Este APK possui ID de instalação independente com.aurora.launcher.mare. O catálogo de 250 referências acompanha a versão; contém componentes complementares de bloqueio. O shader e a aparência visual ainda precisam de teste real no Android.

## 1.28.0 Cristal
Central de controles e painel de volume nativos, com aba flutuante arrastável e ativação em Ajustes > Painéis em outros apps. O usuário concede a permissão de exibição sobre outros apps e pode desativar pela central, pela notificação ou pelos Ajustes. A sobreposição usa WindowManager e a API pública de blur entre janelas do Android 12+, com material escuro quando o recurso ou o modo de transparência não permite desfoque. Não usa captura de tela, root, Shizuku nem acessibilidade para controlar teclas. A barra de volume de mídia abre pela aba lateral, é ajustável por arrasto, oferece mixer expandido e mantém as teclas físicas sob o Android. O painel é recolhido quando o aparelho bloqueia; janelas protegidas podem ocultar sobreposições. Conexões e outros ajustes restritos levam à configuração do sistema. A permissão opcional de modificar configurações permite ajustar o brilho.

Referências consultadas: OpenShade (gesto e blur condicionado ao dispositivo), Liquidy (barra compacta expansível), QuickSettings (blur delimitado) e Stylish Volume (alternativa de material). A implementação é própria e mantém a identidade visual do AURA. Documentação do Android: https://source.android.com/docs/core/display/window-blurs

A coleção offline é agora WebP, 1440 × 2560, qualidade 91. Preferências e backups com nomes PNG continuam compatíveis. As miniaturas e arquivos de licenças permanecem incluídos. O ID com.aurora.launcher.mare e o certificado do APK Maré de teste foram preservados; build-apk.sh usa esse ID por padrão. A chave privada de teste permanece fora do ZIP de fontes. Android 8+; desfoque entre janelas requer Android 12+ e suporte do aparelho. Teste de interação em um aparelho real ainda pendente.

## 1.35.0 — Liquid Glass compartilhado e bloqueio
- `GlassKit` centraliza o vidro: DOCK (leve), MENU (mais contraste), LOCK e CONTROL. `LiquidSurface` recebe um perfil que ajusta véu, escurecimento (em função do brilho do papel de parede), desfoque e luz da borda (concentrada de um lado). Sem shader (Android < 13) aplica saturação por filtro de cor. Reduzir transparência vira superfície sólida e sem sombra.
- `LockScrim`: véu azul-marinho que escurece só a região do relógio, conforme o brilho do papel de parede e a posição escolhida.
- Bloqueio: data maior acima do relógio, widgets compactos (68 dp), atalhos de 56 dp na base, botão de entrada em vidro CONTROL. Editor do bloqueio: prévia grande e fixa no topo, atualizada ao tocar; Aplicar salva, Cancelar descarta.
- Dock e busca usam o perfil DOCK; painéis que usam `PanelMaterial` (ajustes, menus) usam MENU.
- Não compilado neste ambiente. Falta compilar e ver no aparelho (A15), principalmente contraste com wallpapers claros e o custo do desfoque.

## 1.36.0 — fidelidade às referências do iOS
- Bloqueio: data curta acima de um relógio alto (40% da tela, condensado, esticado na vertical, em uma linha por padrão), cartões de notificação de vidro (`Notifications.lockCards`, no máximo 2; texto só aparece com o aparelho e o AURA desbloqueados, senão mostra o app e "Notificação"), widgets em anel (`LockRing`), botões redondos de lanterna (`TorchGlyph`) e câmera, texto de entrada no centro e barra inferior. Padrões novos valem para quem nunca salvou essas opções.
- Painel de comandos: grade de bolhas de vidro (`QuickPanel.bubble`), grupo de conexões 2x2, Foco em cápsula e sliders verticais de brilho e volume (`PillSlider`).
- Ainda sem a mesma revisão: grade da tela inicial e pastas (Biblioteca de Apps).
- Não compilado neste ambiente.

## 1.37.0 — tela inicial e Biblioteca de Apps
- Tela inicial: barra inferior só com a pílula "Pesquisar" (compacta, centralizada, vidro DOCK) acima da dock; rótulos de 12 sp. Os atalhos que saíram (Biblioteca, Hoje, Jarvis, Ajustes, Central, Notificações, Personalizar) ficam em segurar a pílula; a Biblioteca também abre deslizando para cima. Ajuste "Barra inferior só com Pesquisar" volta à barra antiga.
- Biblioteca: barra de busca larga de vidro com a dica "Biblioteca de Apps" centralizada, pastas de vidro com cantos de 36 dp (três ícones grandes e um quadrante de quatro pequenos, sem fundo) e rótulo abaixo.
- Não compilado neste ambiente.

## 1.38.0 — Liquid Glass revisado
- `LiquidSurface`: véu e escurecimento bem mais leves (o papel de parede aparece através do vidro), brilho de topo mais forte, brilho interno sob a borda e borda fina com a luz concentrada de um lado. Sem papel de parede por trás (janelas, folhas), em vez do cinza opaco antigo, desenha um vidro sintético translúcido com a mesma borda e brilho. Padrões novos: altura da lente 16, refração 30, vivacidade 145 (valem para quem não mexeu nesses sliders).
- Dock: corpo escuro bem mais claro, reflexo mais visível; margem padrão 10 dp.
- Biblioteca de Apps e widgets da tela inicial usam o perfil CONTROL (`TileSurface` com perfil).
- Relógio: fontes "iPhone (grande)" e "OPPO (fina)" (fontes do sistema com peso e esticamento próprios; as fontes originais da Apple e da OPPO são proprietárias e não vêm no app, use "Importada" para carregar um .ttf seu). Padrão: iPhone, peso Bold, em Cristal (vidro). O mesmo relógio vale para a tela de bloqueio e a tela inicial.
- Não compilado neste ambiente.

## 1.42.0 — vidro e widgets debaixo do dedo
- `LiquidSurface`: o véu e o escurecimento agora são gradientes radiais em cache (`Veil`): centro quase transparente, mais corpo na borda; a borda interna usa a mesma luz direcional da borda externa (sem branco uniforme); o reflexo do toque se aproxima do alvo com suavização e estabiliza quando o dedo para, enquanto o reflexo por posição continua sem atraso. Parado, não há redesenho contínuo (só enquanto a luz converge). Dispersão cromática padrão 11 para 8.
- `WidgetStack`: o cartão acompanha o dedo, o próximo entra junto, passar de volta pelo ponto inicial inverte o sentido, e ao soltar conclui (mais de um terço ou gesto rápido) ou reverte a partir da posição atual. Dedo novo durante a animação continua de onde o cartão está. Reduzir movimento troca a animação por troca direta. Decisões em `StackMath` (testadas).
- `BatteryCard`: anel colorido por estado, porcentagem grande, raio ao carregar, texto "Carregando", "Carga completa", "Bateria baixa" ou "Em uso" (`BatteryState`, testado).
- Calendário da pilha: número do dia grande, dia da semana pequeno em cor de acento, mês ao lado.
- Pasta: o código já retoma da posição e do tamanho atuais (`FolderMotionDialog.move` parte de `progress`); não alterado nesta rodada.
- Não compilado nem medido em aparelho neste ambiente.
