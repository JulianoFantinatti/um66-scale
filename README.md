# UM66 Scale

Aplicativo Android nativo (**Kotlin + Jetpack Compose + Material 3**) 100% offline e sem login para leitura e gestão de pesagens da balança Bluetooth **UM66** (protocolo **OKOK / Chipsea Broadcast V2 `0xC0`**).

## Protocolo BLE da UM66

A balança transmite apenas por **BLE Broadcast passivo (`ADV_NONCONN_IND`)**, sem conexão GATT e sem nome anunciado (`N/A`). O byte baixo do *Company ID* é fixo (`0xC0`) e o byte alto é o contador sequencial da medição (`0xXXC0`).

| Campo | Tamanho | Descrição |
|---|---|---|
| Company ID (LE) | 2 bytes | `0xC0` (assinatura) + `seq` (contador sequencial) |
| Peso bruto (BE) | 2 bytes | `rawWeight / 100` em kg (ou `/ 10` conforme flag `cmd`) |
| Impedância bruta (BE) | 2 bytes | `0`, `5000` ou `6000` são sentinelas fixas; valores em `1500..12000` viram BIA real (`Ω`) |
| Product ID (BE) | 2 bytes | Ex.: `0x0A01` |
| `cmd` (Flags) | 1 byte | Bit 0 = travado (`0x25` travado, `0x24` oscilando); `0x30` = unidade; `0x0E` = divisor |
| MAC embutido | 6 bytes | Endereço Bluetooth da balança |

## Recursos

- Leitura BLE automática ao subir na balança, com deduplicação e **Inspetor BLE ao vivo** (hex bruto).
- Múltiplos perfis locais salvos com **Room SQLite (WAL)**, sem necessidade de conta.
- Salvamento automático ao travar (`0x25`), com **alerta de variação > 4 kg** (configurável) para confirmar troca de perfil.
- Cálculos de **IMC (faixas OMS)**, faixa de peso ideal e composição corporal completa (**Estimado por perfil** ou **Medido via BIA** automaticamente).
- Gráficos interativos em **Compose Canvas** (7d, 30d, 90d, 1 ano) com sobreposição de 2 métricas e comparativo **Antes vs. Depois**.
- Histórico agrupado por mês com tags, anotações, troca de perfil e desfazer exclusão.
- Backup e exportação em **CSV (UTF-8 BOM)** e **JSON** (importação idempotente).
- Exportação opcional unidirecional para o **Google Health Connect** por perfil.

## Instalação

Compile o APK com `./gradlew assembleDebug` (veja abaixo) e transfira `app/build/outputs/apk/debug/app-debug.apk` para o seu aparelho Android, habilitando *"Instalar apps desconhecidos"* para o navegador/gerenciador de arquivos se solicitado.

## Build e Testes

Requer JDK 17+ e Android SDK (`compileSdk 36`, `targetSdk 35`, `minSdk 26`):

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

O APK compilado é gerado em `app/build/outputs/apk/debug/app-debug.apk`.
