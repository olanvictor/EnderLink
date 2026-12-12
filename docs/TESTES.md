# Matriz de testes e critérios de aprovação

| Item | Resultado nesta entrega |
|---|---|
| Núcleo Java sem Android | Ver relatório de execução |
| Android SDK/Gradle | Não instalado no ambiente de geração |
| Build Go Android/NDK | Não executado; requer acesso a dependências |
| Atualização real APK→APK | Não executada |
| PS5 / PS4 / Xbox / Switch | Não executados |
| Minecraft 26.70 / Geyser atual | Não validado |

## Teste físico
1. Instale o debug, conceda notificação opcional, conecte celular e console à mesma rede Wi-Fi sem isolamento de clientes; confirme versão Bedrock exata e porta de sinalização. Não mude a configuração do Nexus para testar.
2. Diagnosticar: registrar DNS, HTTPS, HTTP, UDP. Não compartilhe IP privado público/identificadores sensíveis nos logs.
3. NetherNet: iniciar; confirmar processo e anúncio; abrir Minecraft, localizar mundo LAN, tentar entrar. Registrar erro completo e logs de console/servidor, sem credenciais. Se HTTPS-only ou 26.70 falhar, não mudar autenticação, não ignorar TLS; verificar upstream e Geyser.
4. Validar login real com a conta original, permissões, 30 min de jogo, sair/reconectar. Testar PS4, PS5, Xbox One/Series, Switch separadamente. Para Switch pode ser preciso método alternativo, não implementado.
5. Trocar de rede e confirmar encerramento, testar duas tentativas, porta indisponível, IP incorreto, botão encerrar, fundo/retorno, notificações negadas, consumo de RAM/bateria, rotação e teclado.
6. Atualizador: instalar dois builds release assinados com mesma chave, versionCode crescente; publicar em repo de testes e verificar aceitação do Android, persistência dos favoritos, rejeição de hash errado, assinatura diferente, downgrade, instalação sem autorização, interrupção de download, conexão ativa. Não teste com credenciais pessoais.

## Go / Android
O upstream foi escolhido por transferência direta, mas seus templates de login LAN são dependentes da versão; testes no desktop não provam Android. Android pode impedir acesso a interfaces/netlink ou execução do PIE empacotado. Se ocorrer, portar o core para biblioteca JNI/gomobile e obter endereços via Android ConnectivityManager. O build e essa adaptação são gates, não recursos validados.
