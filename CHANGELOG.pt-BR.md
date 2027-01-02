# Changelog (Português do Brasil)

The Brazilian Portuguese release notes, shown in the app when its language is
Brazilian Portuguese, and for every other Portuguese region without its own
file. European Portuguese is in [CHANGELOG.pt-PT.md](CHANGELOG.pt-PT.md).
Every version section mirrors the one in [CHANGELOG.md](CHANGELOG.md), with
these subsections in this order: `### Novidades`, `### Melhorias`,
`### Correções`, `### Problemas conhecidos`. Versions before 0.13.0 exist
only in English.

## [Unreleased]

## [0.16.0] - 2027-01-02

### Novidades
- Suas solicitações do Seerr em um só lugar: a nova página “Solicitações” mostra o que está aberto, disponível ou recusado, e você pode retirar uma solicitação ali ou na página do título. Em Configurações › Solicitações você também coloca as que aguardam aprovação na tela inicial e na busca

### Melhorias
- A sincronia das legendas agora pode ser ajustada em até 10 minutos para qualquer lado, e segurar a tecla chega lá mais rápido. Legendas dentro do arquivo de vídeo só podem ser exibidas até cerca de 2 minutos mais cedo e, quando atrasadas, faltam por esse mesmo tempo após um início ou salto

### Correções
- Filmes com várias faixas de áudio ou legendas em formatos diferentes agora reproduzem a faixa escolhida
- Avançar durante uma breve queda de rede não encerra mais a reprodução com um erro
- “Tentar novamente” após um erro de reprodução agora continua de onde a reprodução parou
- OK em “Tentar novamente” após um erro de reprodução agora funciona no primeiro toque
- A busca por voz agora assume sozinha o que você diz. O Glacier escuta por conta própria em vez de usar a janela do Google, por isso pede uma vez o microfone

## [0.15.1] - 2026-12-25

### Correções
- A reprodução não trava mais quando um receiver ou uma TV deixa de aceitar o som como bitstream. Nesse caso o Glacier decodifica o som (#74)
- DTS-HD em 96 ou 192 kHz não trava mais depois de um instante quando vai para o receiver como bitstream (#74)

## [0.15.0] - 2026-12-23

### Novidades
- A busca ganhou um botão próprio para busca por voz. Ele aparece em TVs com reconhecimento de fala, não no Fire TV
- O Glacier pergunta se você ainda está assistindo após 3 episódios ou 90 minutos sem apertar nenhuma tecla. Altere ou desative em Configurações › Reprodução
- Filmes e episódios podem ser adicionados a playlists pela página deles e removidos de novo na página da playlist

### Correções
- O Glacier não trava mais ao iniciar quando o servidor lista um título duas vezes (#68)
- Ao remover um título de uma playlist, o foco vai para o próximo em vez de voltar ao topo da página

## [0.14.0] - 2026-12-17

### Novidades
- O Glacier agora fala polonês, chinês (simplificado), húngaro e romeno

### Correções
- As configurações mostram de novo a versão atual do servidor em vez da salva ao entrar
- Uma tecla ainda pressionada quando o próximo episódio começa não avança mais no novo episódio
- Direita no último cartão de uma linha fica ali em vez de pular para a barra de navegação
- Para baixo a partir do elenco em uma página de detalhes leva direto à próxima linha

## [0.13.0] - 2026-12-10

### Novidades
- Continuar assistindo no início pode mostrar imagens dos episódios em vez das imagens da série. Ative em Configurações › Início › Imagens dos episódios (#60)
- O Glacier agora fala francês, holandês, português e italiano

### Correções
- A prévia ao avançar no player mostra de novo a imagem certa em vez de um corte por várias imagens
- Vídeos em arquivos MKV com faixas compactadas com zlib voltam a tocar em vez de falhar na hora (#65)
- Uma falha de reprodução não reduz mais a qualidade da próxima inicialização (#65)
- Um título em duas linhas no destaque não empurra mais a etiqueta “Continuar assistindo” até a barra de navegação. A descrição mostra então duas linhas
