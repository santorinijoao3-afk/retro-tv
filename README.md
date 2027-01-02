# 🎮 Retro TV

**Jogos clássicos na sua Android TV, com cara de console de verdade.**
Nintendo, Super Nintendo, Game Boy Advance, Mega Drive, PlayStation e Arcade num só lugar, abrindo direto no controle, sem configurar nada.

> ⚠️ **O Retro TV não vem com jogos nem com BIOS.** Ele só abre os jogos que **você** já tem. Use apenas cópias de jogos que você possui.

---

## ⬇️ Baixar

**[Baixar o Retro TV (APK)](https://github.com/santorinijoao3-afk/retro-tv/releases/latest/download/RetroTV.apk)**

Pela própria TV, com o app **Downloader**: abra o Downloader, digite só isto e aperte **Go**:

```
is.gd/retrotvbr
```

<sub>Endereço completo, se preferir: `https://github.com/santorinijoao3-afk/retro-tv/releases/latest/download/RetroTV.apk`</sub>

Depois de instalado, o Retro TV **avisa sozinho** quando sai versão nova. É só apertar **Atualizar agora** e confirmar. Seus jogos e progressos continuam onde estão.

---

## ✨ O que o Retro TV tem

| | |
|---|---|
| 🗂️ **Organiza sozinho** | Coloque os jogos soltos no pendrive ou baixe pela TV: ele descobre de qual videogame é cada um e põe na pasta certa. |
| 🖼️ **Capas automáticas** | As capas das caixas aparecem sozinhas para cada jogo. |
| 🎨 **Uma cor por videogame** | Cada aba (Super Nintendo, Mega Drive, PlayStation…) tem a sua cor. |
| ▶️ **Continuar de onde parou** | Ao abrir um jogo que você já jogou, ele pergunta se quer continuar de onde parou. |
| 🎮 **Guia dos botões** | Ao abrir um jogo, mostra um desenho do controle com o que cada botão faz. Reconhece **controle de Xbox** e controles no **padrão Nintendo**. |
| 📱 **Controle virtual** | Sem controle? Aponte a câmera do celular para o código QR na TV e o celular vira um controle, sem instalar nada. Até 4 celulares, cada um é um jogador. |
| 🔋 **Bateria do controle** | Mostra a carga de cada controle no canto de cima, quando o controle e a TV informam. |
| 🏁 **Feito para rodar liso** | Imagem melhorada quando a TV aguenta; se o jogo começar a pesar, ele volta sozinho para a imagem normal para não travar. |
| ⭐ **Favoritos e últimos jogados** | Os jogos que você mais joga ficam sempre na frente. |
| 🔄 **Atualiza pelo próprio app** | Aviso de versão nova com um botão só. |

## 🕹️ Videogames que ele abre

| Videogame | Arquivos aceitos |
|---|---|
| Nintendo (NES) | `.nes` `.fds` `.zip` `.7z` |
| Super Nintendo | `.sfc` `.smc` `.zip` `.7z` |
| Game Boy Advance | `.gba` `.zip` `.7z` |
| Mega Drive / Genesis | `.md` `.gen` `.smd` `.bin` `.zip` `.7z` |
| PlayStation 1 | `.chd` `.cue` + `.bin` `.pbp` `.m3u`, ou esses dentro de `.zip` / `.7z` |
| Arcade (FinalBurn Neo) | `.zip` com o nome original do jogo (ex.: `kof98.zip`) |

---

## 📖 Guia passo a passo: como colocar jogos

### Jeito 1 — Pelo pendrive (o mais fácil)

1. No computador, abra o pendrive.
2. Copie os jogos **soltos** no pendrive, do jeito que estão. Pode ser:
   - direto no pendrive (fora de qualquer pasta), **ou**
   - dentro de uma pasta chamada `RetroTV`, `retro` ou `jogos`.
3. Tire o pendrive do computador e coloque na TV.
4. Abra o Retro TV. Ele mostra **"N jogos novos na lista"** e já organiza tudo sozinho.

> 💡 Não precisa separar por videogame nem renomear nada. Se preferir organizar você mesmo, a estrutura é `RetroTV/jogos/snes`, `RetroTV/jogos/megadrive`, `RetroTV/jogos/ps1`, `RetroTV/jogos/gba`, `RetroTV/jogos/nes`, `RetroTV/jogos/arcade`.

### Jeito 2 — Baixando direto na TV (Downloader)

1. Abra o **Downloader** (ou outro app que baixa arquivos) e baixe o jogo.
2. Não precisa procurar o arquivo nem descompactar: se vier em `.7z`, o Retro TV abre sozinho.
3. Abra o Retro TV. Em alguns segundos o jogo aparece na lista.

> 💡 Se houver um pendrive conectado, os jogos baixados vão para o pendrive, para não encher a memória da TV.

### Jeito 3 — Botão "Procurar jogos"

O jogo não apareceu, ou está em outra pasta? Aperte **☰** no controle remoto (ou use o botão **Procurar jogos**). Ele mostra onde procurou, o que achou e por que algum arquivo não entrou. Em **Escolher arquivo**, você aponta o jogo.

### Jogos de PlayStation

- O melhor formato é **`.chd`** (um arquivo só, menor). Também funciona `.cue` com os `.bin` do lado.
- Muitos jogos funcionam sem BIOS. Se você tiver a BIOS do seu PlayStation, coloque o arquivo em `RetroTV/system/` no pendrive.

### Jogos de Arcade

- Use o `.zip` com o **nome original** (ex.: `kof98.zip`, `mslug.zip`) feito para o **FinalBurn Neo**.
- Jogos de Neo Geo precisam do `neogeo.zip` (BIOS do Neo Geo, que você mesmo traz) em `RetroTV/system/`.

---

## 🎮 Controles

O guia na tela muda sozinho conforme o controle conectado.

| Ação | Controle Xbox | Padrão Nintendo |
|---|---|---|
| Abrir o jogo / confirmar | **A** | **A** |
| Voltar | **B** | **B** |
| Favoritar um jogo | **Y** | **X** |
| Menu do jogo (salvar, sair…) | **Menu + View** juntos | **+ e −** juntos |
| Colocar ficha (arcade) | **View** | **−** |

Sem controle? Dá para navegar com o controle remoto da TV, ou usar o **📱 Controle virtual** (botão ao lado do Aviso legal): o celular vira um controle no padrão Nintendo, pelo Wi-Fi de casa.

---

## 📺 Testado em

- **TV TCL com Android TV 12** (processador de 32 bits, 2 GB de memória) — todos os jogos testados rodando a 60 quadros por segundo.
- Deve funcionar em outras TVs e TV Boxes com **Android 7 ou mais novo**.

---

## ❓ Perguntas comuns

**O jogo não apareceu.** Use **Procurar jogos**: ele diz o motivo. O formato `.rar` não abre; prefira `.zip` ou `.7z`. Arquivos ainda sendo copiados ou baixados só aparecem quando terminam.

**A TV pediu permissão para "instalar apps desconhecidos".** É normal na primeira atualização: o Android pede uma vez que você libere o Retro TV para instalar a própria atualização.

**Perco meus saves ao atualizar?** Não. Os progressos ficam no pendrive (ou na pasta RetroTV) e continuam lá.

---

## ⚖️ Aviso legal

O Retro TV é **gratuito** e não vem com jogos, BIOS ou qualquer conteúdo protegido. Ele é apenas um tocador: você é responsável pelos arquivos que usar. Nomes e marcas de videogames citados pertencem aos seus donos e aparecem só para dizer com o que o app é compatível.

Os emuladores usados são projetos de código aberto: FCEUmm, Snes9x, gpSP, Genesis Plus GX, PCSX-ReARMed e FinalBurn Neo, rodando com o LibretroDroid (GPL-3.0). Por isso o código do Retro TV também é aberto, aqui mesmo nesta página. O Snes9x e o FinalBurn Neo não permitem uso comercial: o Retro TV nunca será vendido.

---

## 🛠️ Para quem quer compilar

Projeto Android (Kotlin + Jetpack Compose). Os emuladores não ficam aqui no código: baixe os núcleos `*_libretro_android.so` (fbneo, fceumm, genesis_plus_gx, gpsp, pcsx_rearmed, snes9x) do site oficial do libretro e coloque em `app/src/main/jniLibs/armeabi-v7a/`. Depois rode `gradle assembleRelease -Ppublica=true`.

---

Feito com carinho por **Thiago Cesar**. 🇧🇷
