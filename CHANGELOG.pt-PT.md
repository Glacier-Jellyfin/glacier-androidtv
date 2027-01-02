# Changelog (Português de Portugal)

The European Portuguese release notes, shown in the app when its language is
European Portuguese. The Brazilian Portuguese file is
[CHANGELOG.pt-BR.md](CHANGELOG.pt-BR.md).
Every version section mirrors the one in [CHANGELOG.md](CHANGELOG.md), with
these subsections in this order: `### Novidades`, `### Melhorias`,
`### Correções`, `### Problemas conhecidos`. Versions before 0.13.0 exist
only in English.

## [Unreleased]

## [0.16.0] - 2027-01-02

### Novidades
- Os teus pedidos do Seerr num só lugar: a nova página «Pedidos» mostra o que está aberto, disponível ou recusado, e podes retirar um pedido aí ou na página do título. Em Definições › Pedidos também podes pôr os que aguardam aprovação no ecrã inicial e na pesquisa

### Melhorias
- A sincronização das legendas já pode ser ajustada até 10 minutos em qualquer sentido, e manter a tecla premida leva lá mais depressa. As legendas contidas no ficheiro de vídeo só podem ser mostradas até cerca de 2 minutos mais cedo e, quando atrasadas, faltam durante esse mesmo tempo após um início ou salto

### Correções
- Os filmes com várias faixas de áudio ou de legendas em formatos diferentes reproduzem agora a faixa escolhida
- Avançar durante uma breve falha de rede já não termina a reprodução com um erro
- «Tentar novamente» após um erro de reprodução continua agora onde a reprodução parou
- OK em «Tentar novamente» após um erro de reprodução funciona agora à primeira
- A pesquisa por voz agora assume sozinha o que dizes. O Glacier ouve por si em vez de usar a janela da Google, por isso pede uma vez o microfone

## [0.15.1] - 2026-12-25

### Correções
- A reprodução já não bloqueia quando um recetor ou um televisor deixa de aceitar o som como bitstream. Nesse caso o Glacier descodifica o som (#74)
- DTS-HD a 96 ou 192 kHz já não bloqueia passado um instante quando segue para o recetor como bitstream (#74)

## [0.15.0] - 2026-12-23

### Novidades
- A pesquisa tem um botão próprio para a pesquisa por voz. Aparece em televisores com reconhecimento de fala, não no Fire TV
- O Glacier pergunta se ainda estás a ver após 3 episódios ou 90 minutos sem premir nenhuma tecla. Altera ou desativa em Definições › Reprodução
- Os filmes e episódios podem ser adicionados a listas de reprodução na respetiva página e retirados na página da lista de reprodução

### Correções
- O Glacier já não falha no arranque quando o servidor apresenta um título duas vezes (#68)
- Ao retirar um título de uma lista de reprodução, o foco passa para o seguinte em vez de ir para o topo da página

## [0.14.0] - 2026-12-17

### Novidades
- O Glacier agora fala polaco, chinês (simplificado), húngaro e romeno

### Correções
- As definições voltam a mostrar a versão atual do servidor em vez da guardada ao iniciar sessão
- Uma tecla ainda premida quando o episódio seguinte começa já não avança no novo episódio
- Direita no último cartão de uma linha fica aí em vez de saltar para a barra de navegação
- Para baixo a partir do elenco numa página de detalhes leva diretamente à linha seguinte

## [0.13.0] - 2026-12-10

### Novidades
- Continuar a ver no início pode mostrar imagens dos episódios em vez das imagens da série. Ativa em Definições › Início › Imagens dos episódios (#60)
- O Glacier agora fala francês, neerlandês, português e italiano

### Correções
- A pré-visualização ao avançar no leitor volta a mostrar a imagem certa em vez de um corte por várias imagens
- Os vídeos em ficheiros MKV com faixas comprimidas com zlib voltam a reproduzir em vez de falharem logo (#65)
- Uma falha de reprodução já não reduz a qualidade do próximo arranque (#65)
- Um título em duas linhas no destaque já não empurra a etiqueta «Continuar a ver» até à barra de navegação. A descrição mostra então duas linhas
