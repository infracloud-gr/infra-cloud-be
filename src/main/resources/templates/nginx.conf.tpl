server {
    listen 80;
    server_name ${DOMAIN};

    return 301 https://$host$request_uri;
}

server {
    listen 443 ssl;
    server_name ${DOMAIN};

    ssl_certificate     /etc/letsencrypt/live/${PARENT_DOMAIN}/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/${PARENT_DOMAIN}/privkey.pem;

    include /etc/nginx/firewall/${PREFIX}.conf;

    location / {
        proxy_pass http://${VM_IP}:${PORT};

        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}