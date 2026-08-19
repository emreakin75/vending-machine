FROM node:24-alpine AS dependencies

WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci

FROM node:24-alpine AS build

WORKDIR /app
ARG BACKEND_URL=http://backend:8080
ENV BACKEND_URL=$BACKEND_URL

COPY --from=dependencies /app/node_modules ./node_modules
COPY . .
RUN npm run build

FROM node:24-alpine AS runtime

WORKDIR /app
ENV NODE_ENV=production
ENV HOSTNAME=0.0.0.0
ENV PORT=3000

RUN addgroup -S vending && adduser -S vending -G vending

COPY --from=build --chown=vending:vending /app/.next/standalone ./
COPY --from=build --chown=vending:vending /app/.next/static ./.next/static

USER vending
EXPOSE 3000

CMD ["node", "server.js"]
