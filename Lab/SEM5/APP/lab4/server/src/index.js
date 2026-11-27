import http from 'http';
import Koa from 'koa';
import WebSocket from 'ws';
import Router from 'koa-router';
import bodyParser from 'koa-bodyparser';
import jwt from 'koa-jwt';
import cors from '@koa/cors';
import { jwtConfig, timingLogger, exceptionHandler } from './utils.js';
import { initWss } from './wss.js';
import { itemRouter } from './item.js';
import { authRouter } from './auth.js';

const app = new Koa();
const server = http.createServer(app.callback());
const wss = new WebSocket.Server({ server });
initWss(wss);

app.use(cors());
app.use(timingLogger);
app.use(exceptionHandler);
app.use(bodyParser());

// Public routes
const publicRouter = new Router();

publicRouter.get('/health', (ctx) => {
  ctx.body = { status: 'ok' };
});

const prefix = '/api';
const publicApiRouter = new Router({ prefix });

publicApiRouter.use('/auth', authRouter.routes());

app.use(publicRouter.routes());
app.use(publicRouter.allowedMethods());

app.use(publicApiRouter.routes());
app.use(publicApiRouter.allowedMethods());

// Protected routes
app.use(jwt(jwtConfig));

const protectedApiRouter = new Router({ prefix });

protectedApiRouter.use('/item', itemRouter.routes());

app.use(protectedApiRouter.routes());
app.use(protectedApiRouter.allowedMethods());

server.listen(3000, '0.0.0.0');
console.log('started on port 3000');

