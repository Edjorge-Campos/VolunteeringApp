# Laboratório temporário de testes

O Laboratório de testes aparece apenas na build `debug`, no ecrã inicial. Use-o
apenas com um projeto Firebase de desenvolvimento e uma sessão de administrador.
O ecrã mostra o ID do projeto Firebase atual; confirme que é o projeto de
desenvolvimento antes de gerar dados.
Na raiz do repositório, publique as regras e o índice no projeto de desenvolvimento:

```bash
firebase deploy --only firestore:rules,firestore:indexes --project <DEV_PROJECT_ID>
```

Instale a Firebase CLI (`npm install -g firebase-tools`) e autentique-se
(`firebase login`) se ainda não estiver configurada. Substitua
`<DEV_PROJECT_ID>` pelo ID apresentado no Laboratório e confirme que corresponde
ao projeto de desenvolvimento. O índice de `signups` pode demorar alguns minutos
a ficar pronto; aguarde o estado **Enabled/Ativado** na consola Firestore antes
de testar os turnos.

**Gerar 150 utilizadores** cria perfis fictícios, uma data de aniversário inativa
por perfil e uma ou mais inscrições de teste por utilizador nos turnos abertos disponíveis.
Os documentos são guardados exclusivamente em `test_data`; não são criadas contas
Firebase Auth nem escritos dados nas coleções `Users`, `turnos/signups` ou
`aniversarios`. O bot consulta apenas `aniversarios`, por isso estes dados não
desencadeiam mensagens. As inscrições sintéticas aparecem na lista administrativa
de pessoas por turno, identificadas com `(teste)`, mas nunca contam como inscrições reais.

**Limpar todos os dados de teste** apaga apenas documentos `android-test-lab-v1`
da coleção `test_data` pertencentes ao administrador autenticado. O botão pede
confirmação antes de apagar.

As regras Firestore restringem a coleção a administradores e cada administrador
só pode consultar ou apagar os seus próprios documentos de teste.
