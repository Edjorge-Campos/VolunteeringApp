# Test Lab (debug)

O ecrã **Test Lab** só aparece em builds `debug`, na página inicial, e requer conta de administrador. Antes de gerar dados, confirma no topo do ecrã que o ID do projeto Firebase é o de desenvolvimento.

Para publicar as regras e índices nesse projeto:

```bash
firebase deploy --only firestore:rules,firestore:indexes --project <DEV_PROJECT_ID>
```

Se for a primeira vez, o índice de `signups` pode demorar alguns minutos a ficar ativo na consola do Firestore.

- **Gerar 150 utilizadores**: cria dados fictícios (perfis, aniversários inativos e inscrições em turnos abertos) apenas na coleção `test_data`. Não mexe em Firebase Auth, `Users`, `turnos/signups` nem `aniversarios`, por isso o `whatsapp-bot` ignora-os. Na lista de inscritos de cada turno aparecem marcados com `(teste)`.
- **Limpar dados de teste**: apaga os registos `android-test-lab-v1` em `test_data` criados pelo administrador atual.
