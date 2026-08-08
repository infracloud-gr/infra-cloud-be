
apt install nginx certbot python3-certbot-dns-cloudflare -y

mkdir -p /root/.secrets/certbot
echo >> /root/.secrets/certbot/cloudflare.ini <<EOF
dns_cloudflare_api_token = YOUR_CLOUDFLARE_API_TOKEN
EOF

chmod 600 /root/.secrets/certbot/cloudflare.ini

certbot certonly \
    --dns-cloudflare \
    --dns-cloudflare-credentials /root/.secrets/certbot/cloudflare.ini \
    -d "*.viosmash.site" \
    -d "viosmash.site"


