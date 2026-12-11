# APK pelo GitHub Actions

O workflow `Gerar APK instalável` roda em cada push para `main`, em pull requests para `main` e quando for iniciado manualmente pela aba **Actions** do GitHub.

Ele executa testes unitários, lint e `assembleDebug`. Ao terminar, publica `LockIn-<versão>.apk` como o artefato `LockIn-<versão>`. A versão vem da configuração Android do projeto.

## Como instalar

1. Abra o repositório no GitHub e entre em **Actions**.
2. Abra uma execução verde de **Gerar APK instalável**.
3. Em **Artifacts**, baixe `LockIn-<versão>` e extraia o arquivo ZIP.
4. Transfira `LockIn-<versão>.apk` para o celular, permita instalações dessa origem quando o Android solicitar e abra o arquivo.

O workflow usa a chave fixa guardada no Secret `DEBUG_KEYSTORE_BASE64`. O APK mantém a assinatura e o identificador das versões anteriores, permitindo instalar a atualização sem desinstalar. Para publicação na Play Store, configure uma chave de produção própria.
