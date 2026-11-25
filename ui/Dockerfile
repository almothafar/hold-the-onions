FROM node:26-alpine AS build

WORKDIR /app

COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
# Node 26 no longer ships Corepack, so install the pnpm that packageManager pins. Its install script puts the native binary in place.
RUN npm install --global --allow-scripts=pnpm "$(node -p 'require("./package.json").packageManager')"
RUN pnpm install --frozen-lockfile

COPY . .

RUN pnpm run build

# Only the built files ship, served by nginx, which also passes /api on to the gateway. This build of nginx runs as an unprivileged user (101).
FROM nginxinc/nginx-unprivileged:stable-alpine-slim

# Read by nginx/default.conf.template when the container starts.
ENV GATEWAY_API_URL=http://gateway:9000 \
    NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
# A folder of its own, so nginx serves the build and none of the files its image comes with.
COPY --from=build /app/build /srv/ui

EXPOSE 3000
# Healthy once nginx serves the app, whether or not the gateway is up. Alpine's busybox has wget.
HEALTHCHECK --interval=10s --timeout=3s --start-period=10s --start-interval=1s --retries=3 \
    CMD wget -q -O /dev/null http://127.0.0.1:3000/ || exit 1
