import { createAppServer } from './server.js';

const hostname = '127.0.0.1';
const port = Number(process.env.PORT) || 3000;

const server = createAppServer();

server.listen(port, hostname, () => {
  console.log(`Server running at http://${hostname}:${port}/`);
});
