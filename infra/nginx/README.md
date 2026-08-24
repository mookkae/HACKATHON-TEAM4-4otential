# nginx

앱 EC2 의 `/etc/nginx/sites-available/golroom` 사본이다. 서버에만 두면 인스턴스가 사라졌을 때
복구할 근거가 없어 저장소에 남긴다. 서버 설정을 바꾸면 이 파일도 같이 고친다.

## 구성

브라우저와 Vercel 은 443 으로 붙고, nginx 가 `127.0.0.1:8080` 의 앱 컨테이너로 넘긴다.
앱은 루프백에만 묶여 있어 이 경로를 거치지 않으면 외부에서 닿지 않는다.

도메인은 `3-36-94-232.sslip.io` 다. sslip.io 는 이름에 박힌 IP 를 그대로 돌려주므로
DNS 설정이 필요 없다. EC2 퍼블릭 IP 가 바뀌면 도메인과 인증서를 다시 잡아야 한다.

## 서버에 적용

```bash
sudo cp golroom.conf /etc/nginx/sites-available/golroom
sudo ln -sf /etc/nginx/sites-available/golroom /etc/nginx/sites-enabled/golroom
sudo rm -f /etc/nginx/sites-enabled/default
sudo nginx -t && sudo systemctl reload nginx
```

## 인증서

```bash
sudo certbot certonly --webroot -w /var/www/html -d 3-36-94-232.sslip.io \
  --non-interactive --agree-tos --register-unsafely-without-email
```

`certbot.timer` 가 갱신을 맡는다. webroot 방식은 갱신 후 nginx 가 새 인증서를 스스로 읽지 않으므로
`/etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh` 가 reload 를 건다.

```sh
#!/bin/sh
systemctl reload nginx
```

80 번을 닫으면 갱신이 실패한다. 챌린지가 80 으로 들어온다.
