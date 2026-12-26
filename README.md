# ceTap

Aplicativo Android em **Kotlin + Jetpack Compose** para definir aleatoriamente quem será o primeiro jogador em jogos de tabuleiro, cartas ou dinâmicas em grupo.

## Como funciona

1. Os jogadores colocam seus dedos simultaneamente na tela do celular.
2. Cada dedo encostado na tela é exibido em tempo real com uma cor distinta e um halo pulsante.
3. Assim que **2 ou mais dedos** estão encostados, uma contagem regressiva visual (2,5 segundos) é exibida ao redor de cada dedo. Se um novo dedo encostar ou sair antes do fim, a contagem reinicia automaticamente para ninguém ficar de fora.
4. Ao final da contagem, o aplicativo escolhe **aleatoriamente** (usando `SecureRandom`) um dos dedos, destaca o vencedor com foco luminoso, selo **`1º`** e retorno tátil (vibração), atenuando os demais dedos.
5. Depois que todos soltarem os dedos (ou ao tocar em **Nova rodada**), basta encostar novamente na tela para iniciar um novo sorteio.

## Estrutura do projeto

```text
primeiro-jogador/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/cetap/app/
│   │   ├── MainActivity.kt              # Activity principal em tela cheia (edge-to-edge)
│   │   ├── model/
│   │   │   ├── FingerPalette.kt         # Paleta de 12 cores vibrantes para múltiplos toques
│   │   │   └── FingerPickerState.kt     # Estado imutável da tela e fases do sorteio
│   │   ├── domain/
│   │   │   └── FingerPickerEngine.kt    # Máquina de estados multi-toque e sorteio aleatório
│   │   └── ui/
│   │       ├── FingerPickerScreen.kt    # Canvas multi-toque com animações e feedback tátil
│   │       └── theme/Theme.kt           # Tema escuro Material 3
│   └── res/                             # Strings (PT-BR), tema e ícone adaptativo
└── app/src/test/java/com/cetap/app/domain/
    └── FingerPickerEngineTest.kt        # Testes unitários da lógica de seleção
```

## Requisitos e como executar

- **Android Studio** (Ladybug ou mais recente)
- **JDK 17**
- **Android SDK 35** (minSdk 26 / Android 8.0+)
- Dispositivo físico Android com suporte a multi-touch (recomendado para testar 2+ dedos simultâneos)

### Abrir no Android Studio

1. Abra o Android Studio e selecione **Open**.
2. Escolha a pasta `D:\Google Drive\Tools\Codes\primeiro-jogador`.
3. Aguarde a sincronização do Gradle.
4. Conecte um dispositivo Android (ou emulador) e clique em **Run**.

### Rodar testes unitários

No Android Studio, clique com o botão direito em `FingerPickerEngineTest.kt` e selecione **Run 'FingerPickerEngineTest'**, ou via linha de comando após inicializar o wrapper Gradle:

```bash
gradle testDebugUnitTest
```

## Anúncios (AdMob) e Remoção de Anúncios (Google Play Billing)

- **Debug:** usa automaticamente os IDs oficiais de teste do Google AdMob em `app/build.gradle.kts`.
- **Release (antes de publicar no Google Play):**
  1. Em `app/build.gradle.kts` (`buildTypes.release`), substitua `admobAppId` e `ADMOB_BANNER_AD_UNIT_ID` pelos IDs reais da sua conta AdMob.
  2. No Google Play Console (**Monetizar → Produtos → Produtos únicos**), crie e ative um produto único com o ID **`remove_ads`**.
