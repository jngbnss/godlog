# 배포 가이드

## VM이 뭔가요?

**VM(가상 머신)은 인터넷 어딘가에 빌려 쓰는 컴퓨터 한 대**입니다. AWS EC2가 대표적인 예입니다.
24시간 켜져 있어서, 내 PC를 꺼도 폰으로 앱에 들어갈 수 있습니다.

godlog는 사용자가 나 한 명이라 꼭 VM이 필요하지는 않습니다. 아래 세 가지 중 하나를 고르면 됩니다.

| 방법 | 비용 | 준비 시간 | 폰 접속 | 단점 |
|---|---|---|---|---|
| **A. 집 PC + Tailscale** (추천 시작점) | 0원 | 10분 | 됨(내 기기만) | PC가 켜져 있어야 함 |
| B. Oracle Cloud 무료 VM | 0원 | 1시간 | 됨 | 가입에 카드 등록 필요, 설정이 조금 많음 |
| C. 유료 VPS (AWS Lightsail 등) | 월 5천~7천 원 | 30분 | 됨 | 비용 |

처음에는 **A**로 2주 써 보고, PC를 끄는 날이 많아 불편하면 B나 C로 옮기는 걸 권합니다. 옮길 때는 백업 파일 하나로 데이터를 그대로 가져갈 수 있습니다(아래 "다른 서버로 옮기기").

---

## A. 집 PC + Tailscale

Tailscale은 내 PC와 내 폰만 들어올 수 있는 개인 네트워크를 만들어 주는 무료 앱입니다. 앱이 인터넷에 공개되지 않아서 도메인도 필요 없습니다.

### 1. 앱 띄우기 (PC, 저장소 폴더에서 Git Bash)
```bash
scripts/init-env.sh <아이디> '<비밀번호 8자 이상>'
docker compose -f infra/docker-compose.yml --env-file .env up -d --build
scripts/smoke.sh http://localhost:8080 <아이디> '<비밀번호>'   # ok가 10줄 나오면 성공
```
이제 PC 브라우저에서 http://localhost:8080 으로 쓸 수 있습니다.

PC를 켤 때 자동으로 뜨게 하려면 Docker Desktop 설정에서 **Start Docker Desktop when you sign in**을 켭니다. 컨테이너는 `restart: unless-stopped`라서 Docker가 뜨면 같이 뜹니다.

### 2. 폰에서 접속하기
1. PC와 폰에 Tailscale을 설치하고 **같은 계정**으로 로그인합니다(https://tailscale.com/download).
2. PC에서 한 번 실행합니다.
   ```bash
   tailscale serve --bg 8080
   ```
3. 출력된 주소(`https://<PC이름>.<무언가>.ts.net`)를 폰 브라우저에서 엽니다. 홈 화면에 추가해 두면 앱처럼 쓸 수 있습니다.

### 3. 백업을 PC 밖으로 복사하기
백업은 매일 03:30에 `backups/` 폴더에 만들어집니다. PC가 고장 나도 남도록 OneDrive로 매일 복사합니다(PowerShell에서 한 번만).
```powershell
powershell -ExecutionPolicy Bypass -File scripts\offsite-backup.ps1 -Register
```

### 4. 복구 연습 (첫 주 안에 한 번)
```bash
infra/backup/restore-rehearsal.sh    # "복구 리허설 성공"이 나오면 끝
```

---

## B/C. 클라우드 서버(VM)

1. Ubuntu VM을 만들고 Docker를 설치합니다.
2. 방화벽에서 80, 443 포트를 엽니다.
3. 도메인을 하나 사서(연 1~2만 원) A 레코드를 VM의 공인 IP로 연결합니다.
4. VM에서:
   ```bash
   git clone https://github.com/jngbnss/godlog.git && cd godlog
   scripts/init-env.sh <아이디> '<비밀번호>' <도메인>
   docker compose -f infra/docker-compose.yml --env-file .env --profile public up -d --build
   scripts/smoke.sh https://<도메인> <아이디> '<비밀번호>'
   ```
   `--profile public`을 붙이면 Caddy가 함께 떠서 HTTPS 인증서를 자동으로 받습니다.
5. 백업을 서버 밖으로 복사하는 cron을 겁니다(예: rclone으로 Google Drive에 복사).
   ```bash
   # crontab -e
   0 4 * * * rclone copy ~/godlog/backups gdrive:godlog-backups
   ```

---

## 다른 서버로 옮기기
1. 옛 서버: `docker compose -f infra/docker-compose.yml --env-file .env exec backup sh /backup.sh once`
2. 새 서버에 저장소와 `.env`를 준비하고 `db`만 먼저 띄웁니다: `docker compose ... up -d db`
3. 덤프 파일을 복사한 뒤 복원합니다.
   ```bash
   docker compose -f infra/docker-compose.yml --env-file .env exec -T db \
     pg_restore -U godlog -d godlog --clean --if-exists --no-owner < godlog-<시각>.dump
   ```
4. 나머지를 띄웁니다: `docker compose ... up -d --build`

`.env`의 `REMEMBER_ME_KEY`를 그대로 가져가면 폰과 PC가 다시 로그인하지 않아도 됩니다.
