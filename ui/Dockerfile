FROM node:26-alpine

WORKDIR /app

COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
# Node 26 no longer ships Corepack, so install the pnpm that packageManager pins. Its install script puts the native binary in place.
RUN npm install --global --allow-scripts=pnpm "$(node -p 'require("./package.json").packageManager')"
RUN pnpm install --frozen-lockfile

COPY . .

RUN pnpm run build

EXPOSE 3000
CMD [ "pnpm", "run", "serve" ]
