# Launcher HY320

Launcher Android ultraleve para o projetor **HY320 Mini** (Android 11, 1 GB de RAM), feito para usar só com o controle remoto IR (D-Pad) ou com o celular.

**Recursos:** Modo Cinema (fundo preto) · relógio, volume, Wi-Fi e Bluetooth · Opções do desenvolvedor · atalhos do sistema · grade de apps com favoritos e ocultos · painel de RAM com limpeza · calibração de foco · Sleep Timer com tela preta · cartões de HDMI e espelhamento · detecção de pendrive · controle e teclado pelo celular via QR Code.

---

## Passo a passo

### 1. Baixar o APK
1. Abra a página **Releases** deste repositório (barra lateral direita, ou aba **Releases**).
2. Na versão mais recente, em **Assets**, baixe o arquivo **`launcher-hy320.apk`**.
3. Copie o arquivo para um pendrive.

> Não precisa de conta no GitHub nem de compilar nada.

### 2. Instalar no projetor
1. Copie o `app-debug.apk` para um pendrive.
2. Plugue o pendrive no projetor e abra o gerenciador de arquivos.
3. Toque no `launcher-hy320.apk`. Se pedir, permita **instalar de fontes desconhecidas** para o gerenciador de arquivos e volte.
4. Instale e abra.

### 3. Definir como launcher padrão
1. Aperte o botão **Início** do controle.
2. Escolha **Launcher HY320** e **Sempre**.
3. Se não perguntar: Configurações → Apps → Apps padrão → Aplicativo de tela inicial → Launcher HY320.

### 4. Ativar o controle pelo celular
1. No launcher, abra **Controle pelo celular** e ligue.
2. No celular (mesmo Wi-Fi), escaneie o **QR Code** com a câmera ou digite o endereço que aparece na tela.
3. Para controlar **outros apps** (cursor, toque, rolagem, digitar texto, Voltar/Início): no projetor, vá em **Configurações → Acessibilidade → Controle remoto HY320 → Ligar**.
4. O campo de texto do celular só aparece quando você seleciona um campo de texto no projetor.

### 5. Usar no dia a dia
- **OK longo** (ou tecla Menu) num app: Abrir, Favoritar ou Ocultar.
- **HDMI e Espelhar tela:** na primeira vez escolha o app. Para trocar depois, segure OK no cartão.
- **← →** com o foco no volume ajusta o volume.
- **RAM:** OK nela encerra processos secundários e abre o gerenciador de apps.
- **Dormir:** escolha 15, 30 ou 60 min. Qualquer tecla acorda a tela preta.

---

## Quer compilar você mesmo? (opcional)
1. Clique em **Fork** no topo do repositório (precisa de conta gratuita no GitHub).
2. No seu fork, abra **Actions** e habilite os workflows.
3. Execute **Build APK** em **Run workflow** e espere ficar verde (3 a 5 minutos).
4. Na execução, em **Artifacts**, baixe **launcher-hy320-apk** e descompacte.

## Se algo der errado
- **Voltar ao launcher original:** Configurações (cartão "Configurações") → Apps → Apps padrão → Aplicativo de tela inicial. Ou desinstale o Launcher HY320 em Gerenciar apps.
- **Servidor não liga:** confirme que o projetor está no Wi-Fi.
- **Celular não abre a página:** use o mesmo Wi-Fi e desative "isolamento de clientes" do roteador, se houver.
- **Teclado do projetor continua aparecendo:** a ROM ignorou o pedido para escondê-lo. O campo no celular continua funcionando.
- **Opções do desenvolvedor não abrem:** o launcher abre "Informações do aparelho". Toque 7 vezes em "Número da versão".

## Limitações do Android 11 sem root
- Setas e OK do celular só movem o foco dentro do launcher. Em outros apps, use o Touchpad.
- A limpeza de RAM é modesta, porque o Android reinicia processos.
- A tela preta cobre qualquer app só com a Acessibilidade ligada.