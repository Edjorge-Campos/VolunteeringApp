# Test Lab (debug)

O ecrã **Test Lab** só existe em builds `debug` (isolado em `app/src/debug/`), aparece na página inicial e requer conta de administrador. Não é incluído na APK de `release`.

Antes de gerar dados, confirma no topo do ecrã que o ID do projeto Firebase é o de desenvolvimento.

Para publicar as regras e índices nesse projeto:

```bash
firebase deploy --only firestore:rules,firestore:indexes --project <DEV_PROJECT_ID>
```

- **Gerar 150 utilizadores**: cria dados fictícios (perfis, aniversários inativos e inscrições de teste) apenas na coleção `test_data`. Não mexe em Firebase Auth, `Users`, `turnos/signups` nem `aniversarios`, e não se mistura com a lista de inscritos de produção nem com o `whatsapp-bot`.
- **Limpar dados de teste**: apaga os registos `android-test-lab-v1` em `test_data` criados pelo administrador atual.
