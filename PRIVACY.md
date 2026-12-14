# Privacidade — EnderLink (Alpha 7)

O EnderLink não exige conta própria, não contém anúncios e não envia telemetria de uso automaticamente. Esta nota descreve o funcionamento do software experimental; não substitui os termos dos serviços externos.

## Conexões de jogo e atualizações
O gateway consulta e anuncia o servidor Minecraft informado pelo usuário na rede local. O endereço, porta e informações de protocolo são utilizados para estabelecer a conexão. O servidor escolhido e a rede podem processar seu endereço IP. As verificações de atualização e compatibilidade consultam o GitHub, podendo ser desativadas nos ajustes quando automáticas. Logs do gateway ficam no aparelho e não são anexados automaticamente a tickets.

## Atendimento opcional
Ao enviar um ticket, você envia assunto, descrição, versão do app e identificador aleatório ao serviço HTTPS do EnderLink (Cloudflare Workers). Mensagens e respostas ficam em um repositório GitHub privado acessível à equipe autorizada. D1 guarda o identificador, hash SHA-256 da credencial aleatória, número do ticket e data de criação. A credencial do usuário permanece no armazenamento privado do aplicativo e é transmitida via HTTPS para autenticação; não é gravada no ticket GitHub. Não envie senhas, dados pessoais, dados de terceiros ou capturas de tela sensíveis.

O Cloudflare recebe informações técnicas de conexão, incluindo IP, para entregar e proteger o serviço. O código usa contadores com chave derivada de IP por HMAC e janela temporal para limitar abuso; não grava IP bruto na tabela de tickets. GitHub e Cloudflare têm suas próprias práticas de tratamento e retenção de dados. Consulte [GitHub Privacy Statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement) e [Cloudflare Privacy Policy](https://www.cloudflare.com/privacypolicy/).

Avisos de respostas são opcionais e desligados inicialmente. Quando habilitados, o Android consulta periodicamente o ticket aberto (aproximadamente a cada 6 horas, sujeito ao sistema). O aviso não contém texto do atendimento e não utiliza serviço externo de push. Desative na tela de suporte.

## Encerramento, exclusão e retenção
Encerrar um ticket não apaga o histórico. Limpar dados do app ou iniciar outro ticket após encerramento elimina o acesso local anterior; não apaga os dados remotos. Antes de perder esse acesso, peça a exclusão enviando uma mensagem no ticket aberto. A equipe deve confirmar a solicitação pelo próprio ticket e remover a issue e o vínculo no D1. Se não tiver mais a credencial, contate os responsáveis pelo [repositório](https://github.com/olanvictor/EnderLink) sem publicar dados pessoais ou tokens.

Meta operacional proposta para a Alpha 7, sujeita à confirmação do responsável antes da publicação: revisar tickets semanalmente, encerrar os inativos há 90 dias e excluir registros encerrados há mais de 30 dias. Contadores antigos devem ser limpos diariamente. A exclusão de cópias de segurança e registros dos provedores depende das políticas deles. Não há exclusão automática de issues nesta versão; a equipe deve executar e verificar a rotina documentada.

## Contato
Equipe do EnderLink, pelo atendimento do aplicativo ou pela página pública do projeto. Não use issues públicas para compartilhar informações pessoais.

Esta política deve ser aprovada pelo responsável pelo serviço antes de disponibilizar a Alpha 7 ao público.
