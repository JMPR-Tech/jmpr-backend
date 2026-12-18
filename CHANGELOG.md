# Changelog

Todas as mudanças relevantes do backend do Jumper Guard ficam registradas aqui.
O projeto segue o [Versionamento Semântico](https://semver.org/lang/pt-BR/):
correção sobe o último número, funcionalidade nova sobe o do meio e mudança que quebra a API sobe o primeiro.

## [1.0.0] - 2026-12-18

Primeira versão publicada.

### Adicionado
- Clientes e contas digitais, com status ativa, bloqueada ou encerrada.
- Depósito e consulta de saldo.
- Pix com validações (valor, chave, conta de origem e destino, saldo) e classificação de risco pela API de ML.
- Pausa Preventiva: Pix de alto risco aguarda verificação; aprovar ou cancelar pela Central de Segurança.
- Confirmação e cancelamento de Pix, com trava das contas no débito e no crédito.
- Horário de proteção configurável, com aviso para Pix fora do horário.
- Histórico e extrato de movimentações.
- Login, logout e consulta da sessão (`/api/auth`).
- Assistente virtual com conversas separadas por cliente.
- Tratamento de erros padronizado nas respostas da API.
- Deploy no Render com banco no Neon.
- CI com os testes a cada PR e push.

### Problemas conhecidos
- As rotas não exigem autenticação e o backend confia no `clienteId` e no `contaId` enviados pelo cliente.
- Pix pode falhar enquanto a API de ML está acordando (partida a frio).
- O saldo é checado ao criar o Pix e debitado só na confirmação; um segundo Pix pendente pode falhar só nessa etapa.
- O assistente pode responder com markdown.
- Conversas criadas antes da separação por cliente não aparecem para nenhum cliente.
