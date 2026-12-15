# Minecraft Code Samples

비공개 프로젝트에서 쓰던 코드 중 공개할 수 있는 부분을 골라, 따로 빌드되도록 정리한 저장소입니다.
그래픽과 게임 데이터는 뺐고, HUD 는 단색 도형으로 그립니다.

| 폴더 | 내용 | 환경 |
|---|---|---|
| [`player-data`](player-data) | 플레이어 데이터 비동기 저장 (SQLite / MySQL) | Paper 1.20.6+, Java 21 |
| [`particle-budget`](particle-budget) | 파티클 패킷 제한 | Spigot 1.12.2, ProtocolLib, Java 8 |
| [`hud-sync`](hud-sync) | 서버 값을 클라이언트 HUD 로 표시 | Paper + Fabric 26.1.2, Java 25 |

## player-data

DB 작업은 전용 스레드 하나에서 순서대로 처리합니다. 나가자마자 다시 들어와도 퇴장 저장이 끝난 뒤에 로드하므로 예전 데이터를 읽지 않습니다.

- 로드는 `AsyncPlayerPreLoginEvent` 에서 하고, 실패하면 접속을 막습니다. 빈 데이터로 덮어쓰는 것보다 낫다고 봤습니다.
- 저장 스레드에는 불변 스냅샷만 넘깁니다.
- 커넥션이 하나라 처리량에는 한계가 있습니다. 여러 서버가 같은 DB 를 쓰려면 서버 간 잠금이 따로 필요합니다.

먼저 볼 파일: [`ProfileManager`](player-data/src/main/java/dev/leeeunseok/playerdata/ProfileManager.java), [`ProfileManagerTest`](player-data/src/test/java/dev/leeeunseok/playerdata/ProfileManagerTest.java)

## particle-budget

스킬 파티클이 한 알에 패킷 하나씩 나가서, 사람이 모이면 전체 패킷 수가 인원의 제곱으로 늘던 문제를 줄인 플러그인입니다. 받는 사람마다 50ms 동안 받을 양을 정하고, 먼 파티클부터 솎아냅니다.

원래 프로젝트에서 테스트 클라이언트로 잰 값입니다. 한 사람이 1초에 받는 파티클 수입니다.

| 상황 | 평균 | 최대 |
|---|---|---|
| 10명, 제한 없음 | 6,000 ~ 8,300 | 8,500 ~ 49,000 |
| 10명, `all` | 4,500 | 6,100 |
| 10명, `reduced` | 3,700 | 4,700 |
| 10명, `minimal` | 2,100 | 2,400 |

20명일 때는 제한이 없으면 8명이 응답 없음으로 끊겼고, 제한을 켜면 끊긴 사람이 없었습니다.
누가 쓴 스킬인지는 구분하지 못합니다. 가까운 곳에 사람이 많으면 내 스킬도 같이 줄어듭니다.

먼저 볼 파일: [`BudgetRules`](particle-budget/src/main/java/dev/leeeunseok/particlebudget/BudgetRules.java)

## hud-sync

모드가 접속할 때 프로토콜 번호를 보내고, 서버는 번호가 맞는 플레이어에게만 값이 바뀔 때 패킷을 보냅니다. 모드가 없거나 플러그인이 없는 서버에서는 바닐라 HUD 가 그대로 나옵니다.

![HUD](docs/hud.png)

먼저 볼 파일: [`HudChannel`](hud-sync/paper/src/main/java/dev/leeeunseok/hudsync/HudChannel.java), [`HudSyncClient`](hud-sync/fabric/src/main/java/dev/leeeunseok/hudsync/client/HudSyncClient.java)

## 빌드

JDK 25 가 필요합니다.

```
./gradlew build
```
