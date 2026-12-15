FROM ghcr.io/puppeteer/puppeteer:22

# ghcr.io/puppeteer/puppeteer already includes:
# - Node.js 20
# - Google Chrome (stable) pre-installed
# - All required system libs for Puppeteer/Chromium

USER root

WORKDIR /app

COPY package*.json ./
RUN npm install

COPY . .

EXPOSE 3001
CMD ["node", "index.js"]
