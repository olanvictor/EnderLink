# EnderLink · O.L.A.N. Studio

Android nativo, gratuito, sem publicidade, sem cadastro. Versão experimental 0.1.0-alpha.6.

**Estado:** Alpha 3 validada em um Moto G22 com Minecraft Bedrock Windows 26.70 e servidor Geyser/Floodgate. Alpha 4 acrescenta diagnóstico e apoio voluntário. Alpha 3 também enviou a transferência em um PS5 real, mas a conexão remota falhou (Door / InitialConnection-115). Alpha 5 prepara sinalização HTTPS e amplia o prazo de transferência; precisa de teste físico antes da publicação. Gameplay nos consoles e reconexão repetida ainda não confirmados.

## Como obter o APK experimental sem Android Studio

1. Extraia o ZIP em `D:\EnderLink`. Instale GitHub CLI (`winget install --id GitHub.cli -e`) se necessário e abra PowerShell.
2. Se quiser publicar o código publicamente na conta olanvictor, execute `powershell -ExecutionPolicy Bypass -File .\scripts\publicar.ps1` a partir dessa pasta. O script cria um repositório novo, não sobrescreve outro. Alternativamente crie o repositório manualmente e envie os arquivos incluindo `.github`.
3. No GitHub, abra **Actions > Android alpha**. O push em main dispara testes, build do motor e do APK debug. Se necessário use Run workflow. Só se todos os passos passarem, baixe o artefato `EnderLink-debug` e extraia `app-debug.apk`.
4. Instale via ADB (`adb install -r .\app-debug.apk`) ou abra o APK no celular. O debug é descartável: cada runner pode gerar uma chave debug diferente. Não é o canal de atualização permanente.
5. O build com Android SDK 35, Gradle 8.9, JDK 17, NDK 27.2 e Go 1.25 inclui o core experimental. Em Android Studio, sem executar o script do core em Linux/WSL, apenas o modo legado estará disponível.

## Funcionalidades presentes no código
- Interface Java Android nativa (sem WebView, sem Electron), tema grafite e lavanda, seleção informativa PS4/PS5/Xbox/Switch, nome/endereço/porta, favoritos e histórico de tentativas, logs e diagnóstico.
- Diagnóstico DNS, GET HTTPS/HTTP `/v1/join` e ping RakNet UDP; tempo HTTP não é ping de jogo; não responde não equivale a servidor offline.
- Modo RakNet legado: responde descoberta UDP e retransmite datagramas com sessões limitadas, apenas IPv4/sub-rede Wi-Fi. Não garante autenticação ou compatibilidade do protocolo. O celular precisa continuar ligado. Minecraft atual 26.60+ não usa esse transporte para jogar.
- Modo NetherNet: serviço Android inicia binário experimental compilado do NetherNetProxy MIT, commit 2dd77a2c34402c264b5da4b495ce7adc0a32b390 (v0.2.1) na Alpha 6, atualizado na Alpha 7 conforme abaixo, com adaptação IPv4 para Android. O nome cadastrado é rótulo local; a LAN NetherNet anuncia o nome real do destino. A consulta do destino pelo gateway suporta Auto (HTTPS primeiro, HTTP como alternativa explícita nos logs), HTTPS obrigatório ou HTTP. A verificação de certificado e hostname permanece ativa; o servidor precisa de certificado confiável para clientes que exigem HTTPS. O modo Auto não ignora erros de certificado reconhecidos. A preferência é global e aplica na próxima inicialização do gateway. O modo não promete contornar os requisitos TLS do console. O próprio servidor precisa receber a segunda conexão e validar a identidade. Sem DNS modificado, sem contas auxiliares.
- O gateway roda em foreground service, para se trocar a rede, não abre portas no roteador. Use somente Wi-Fi privado confiável; o core upstream pode escutar todas as interfaces (revisar isolamento antes de release). A escolha do console é informativa nesta alpha: não há motor específico por fabricante.
- Atualizador consulta releases públicos ao abrir o app (intervalo mínimo de 15 minutos), periodicamente a cada 6, 12 ou 24 horas (JobScheduler, sem horário exato) e manualmente; respeita opção de pré-release. Baixa só mediante ação do usuário, checa tamanho, SHA-256 fornecido pela API GitHub, package ID, versionCode e certificado do APK, e usa PackageInstaller com confirmação do Android. Não é instalação silenciosa. Sem download automático nesta versão.

## Publicação assinada permanente
Gere uma chave sua, offline, e mantenha backup seguro (`keytool -genkeypair -v -keystore EnderLink-release.jks -alias enderlink -keyalg RSA -keysize 3072 -validity 10000`). Nunca inclua a chave no Git. Configure secrets do repo: `ENDERLINK_KEYSTORE_B64`, `ENDERLINK_STORE_PASSWORD`, `ENDERLINK_KEY_ALIAS`, `ENDERLINK_KEY_PASSWORD`. Para obter base64 local: `[Convert]::ToBase64String([IO.File]::ReadAllBytes('CAMINHO_COMPLETO_DO_JKS'))` (não cole em chat, só no secret). A versão debug não atualiza para a release de outra assinatura; desinstalação de debug perde dados locais.

Aumente `versionCode` e `versionName` em `app/build.gradle` a cada versão. Faça commit, crie tag `v0.1.0-alpha.6`, envie. O workflow gera APK assinado, manifesto `EnderLink-vcN.json` e SHA256SUMS, verifica assinatura e cria **release rascunho** marcada pré-release. Revise logs, licenças transitivas, teste celular/console e só então publique manualmente. O atualizador requer os assets `EnderLink.apk` e `EnderLink-vcN.json`, digest `sha256:` na API e a mesma chave. Usuários alpha devem ativar versões experimentais.

## Testes
`bash scripts/test-core.sh` executa testes JVM sem Android. `scripts/build-core.sh` também executa testes upstream antes de cross-compilar. Ver `docs/TESTES.md` para hardware. Sem alterações no Nexus SMP; use IP e porta reais da alocação Geyser, não porta Java.

## Fontes e licenças
- https://github.com/FlowLabsWorks/NetherNetProxy/tree/2dd77a2c34402c264b5da4b495ce7adc0a32b390 (MIT; build copia licença no APK e lista dependências). Licenças transitivas precisam de revisão/inclusão antes de publicação pública do APK.
- https://geysermc.org/blog/preparing-for-nethernet/
- https://github.com/GeyserMC/Geyser/issues/6973 e /6993 (problemas 26.70/HTTPS).
- https://developer.android.com/reference/android/content/pm/PackageInstaller
- https://docs.github.com/en/rest/releases/releases

EnderLink não é afiliado à Mojang, Microsoft, Nintendo ou Sony. Nome comercial provisório (existem outros projetos EnderLink). A publicação do código-fonte não estabelece registro de marca. Licença do código próprio a definir pelo titular antes da distribuição pública definitiva.

## Apoio voluntário

Veja [Apoie o EnderLink](SUPPORT.md). Nenhum pagamento é necessário e ainda não há canal financeiro oficial.

## Diagnóstico de reconexão

Alpha 5 amplia o timeout da sessão virtual de 45 para 90 segundos para clientes lentos. Não é uma correção confirmada de reconexão. Ative logs avançados antes de iniciar o gateway para capturar IDs e tamanhos dos pacotes. O contador de transferências não confirma autenticação ou entrada no servidor real.

## Alpha 6 — Protocol Watch e preferências

- Aviso persistente de atualização elegível na tela inicial, separado por canal estável/experimental. Falha de rede não apaga a última disponibilidade conhecida.
- Ajustes de aparência escuro, claro e sistema; manter tela ligada opcionalmente; frequência de verificação 6/12/24 h.
- Importação e exportação de favoritos JSON pelo seletor de documentos do Android; importação validada e confirmada, sem iniciar conexão. Limite de 100 servidores.
- Tela de compatibilidade lê relatório público da branch `protocol-status`. Execute o workflow **EnderLink Protocol Watch** manualmente para a primeira coleta; depois a programação ocorre a cada seis horas, sujeita ao agendamento do GitHub. Monitora Java, Bedrock, esquemas Bedrock, NetherNetProxy, Geyser, Floodgate e ViaVersion. Falhas de fontes são marcadas explicitamente. Novas versões e mudanças nos pacotes geram issues de revisão; resultados não garantem compatibilidade.
- O motor permanece v0.2.1, fixado no mesmo commit da Alpha 5. Nenhuma atualização automática de dependências ou alteração do servidor. Gameplay no PS5 e HTTPS real ainda aguardam validação.
- Testes do monitor: `python3 scripts/test-protocol-watch.py` (fixtures sem acesso à rede). A primeira execução ao vivo ainda precisa ser validada.

## Alpha 7 — desenvolvimento (não publicado)

Branch experimental `alpha7-support`: tela de atendimento sem cadastro, API HTTPS para tickets privados e preparação de banco D1. A tela usa o endpoint HTTPS oficial no build de desenvolvimento. Criação de ticket e leitura de resposta foram validadas via PowerShell com dados sintéticos. Não publicar antes dos testes Android e revisão de privacidade. Sem envio automático de logs; avisos opcionais por consulta periódica, sem push externo. Exclusão remota é manual nesta etapa. Consulte a [privacidade](PRIVACY.md) e o [histórico das primeiras Alphas](HISTORY.md). Veja [implantação e limitações](support-worker/README.md). O motor passa a usar o commit upstream pós-v0.2.1 `c8173c9c91a552dd12f46f7f377fb44b7a651294`, que atualiza Pion SCTP (1.12.3) e transport/v5 (5.1.7), sem alterar templates de pacotes. HTTPS Warden, Xbox, PS5 e Bedrock 26.71 aguardam teste real. Sinalização permite até 8 s para cada operação de conexão/leitura, em vez de 3,5 s no início e 2,5 s no diagnóstico; distingue timeout de falha de certificado, sem desabilitar validação TLS. Java 26.4.1, Bedrock 26.71, Geyser 2.13.0-b1359, Floodgate 2.2.5-b143 e ViaVersion 5.13.2 foram observados pelo monitor em 29/12/2026, não são dependências embarcadas. Timeout em `/v1/join` pode indicar host/porta TCP incorretos, sinalização indisponível ou latência; atualizar o motor não prova a correção. Não criar tag de release antes da revisão.
