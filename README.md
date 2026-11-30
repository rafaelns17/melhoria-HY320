# Launcher HY320

Launcher Android ultraleve para o projetor **HY320 Mini** (Android 11, 1 GB de RAM), feito para usar só com o controle remoto IR (D-Pad) ou com o celular.

**Recursos:** Modo Cinema (fundo preto) · relógio, volume, Wi-Fi e Bluetooth · Opções do desenvolvedor · atalhos do sistema · grade de apps com favoritos e ocultos · painel de RAM com limpeza · calibração de foco · Sleep Timer com tela preta · cartões de HDMI e espelhamento · detecção de pendrive · controle e teclado pelo celular via QR Code.

---

## Passo a passo

### 1. Colocar o projeto no GitHub

Precisa de uma conta gratuita em <https://github.com>.

**Opção A, pelo site (sem instalar nada)**
1. Clique em **New repository**, dê um nome (ex.: `launcher-hy320`) e crie (pode ser privado).
2. Descompacte o `launcher-hy320.zip` no computador.
3. No repositório, clique em **uploading an existing file** e arraste **o conteúdo** da pasta `launcher-hy320` (as pastas `app` e os arquivos `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `.gitignore`).
4. A pasta `.github` é oculta e às vezes não sobe no arrasto. Confira se ela apareceu. Se não, clique em **Add file → Create new file**, digite o nome `.github/workflows/build-apk.yml`, cole o conteúdo do arquivo `build-apk.yml` e salve.
5. Clique em **Commit changes**, na branch `main`.

**Opção B, pelo Git**
```bash
cd launcher-hy320
git init -b main
git add .
git commit -m "Launcher HY320"
git remote add origin https://github.com/SEU_USUARIO/launcher-hy320.git
git push -u origin main
```

### 2. Gerar o APK
1. No repositório, abra a aba **Actions** (se pedir, clique em habilitar workflows).
2. O workflow **Build APK** roda sozinho a cada envio (ou clique em **Run workflow**).
3. Espere ficar verde (3 a 5 minutos). Se ficar vermelho, abra a execução, copie o erro e peça ajuda.
4. Dentro da execução, em **Artifacts**, baixe **launcher-hy320-apk** e descompacte. O arquivo é o `app-debug.apk`.

### 3. Instalar no projetor
1. Copie o `app-debug.apk` para um pendrive.
2. Plugue o pendrive no projetor e abra o gerenciador de arquivos.
3. Toque no APK. Se pedir, permita **instalar de fontes desconhecidas** para o gerenciador de arquivos e volte.
4. Instale e abra.

### 4. Definir como launcher padrão
1. Aperte o botão **Início** do controle.
2. Escolha **Launcher HY320** e **Sempre**.
3. Se não perguntar: Configurações → Apps → Apps padrão → Aplicativo de tela inicial → Launcher HY320.

### 5. Ativar o controle pelo celular
1. No launcher, abra **Controle pelo celular** e ligue.
2. No celular (mesmo Wi-Fi), escaneie o **QR Code** com a câmera ou digite o endereço que aparece na tela.
3. Para controlar **outros apps** (cursor, toque, rolagem, digitar texto, Voltar/Início): no projetor, vá em **Configurações → Acessibilidade → Controle remoto HY320 → Ligar**.
4. O campo de texto do celular só aparece quando você seleciona um campo de texto no projetor.

### 6. Usar no dia a dia
- **OK longo** (ou tecla Menu) num app: Abrir, Favoritar ou Ocultar.
- **HDMI e Espelhar tela:** na primeira vez escolha o app. Para trocar depois, segure OK no cartão.
- **← →** com o foco no volume ajusta o volume.
- **RAM:** OK nela encerra processos secundários e abre o gerenciador de apps.
- **Dormir:** escolha 15, 30 ou 60 min. Qualquer tecla acorda a tela preta.

---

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
