/**
 * Local dev only: a fake navigator.serial whose one port is a simulated Mettler
 * balance (MockTransport). Injected into the page by the `scale-simulator` plugin
 * in vite.config.ts when VITE_SCALE_MOCK=true in `npm start`; the app never imports
 * it and builds never include it. The app's real WebSerialTransport runs on top of
 * it unchanged, so screens need no mock awareness.
 */
import { MockTransport } from './MockTransport';

// MT-SICS is 8-bit text: one byte per char, the same as WebSerialTransport.
const toBytes = (text: string) => Uint8Array.from(text, (c) => c.charCodeAt(0) % 256);
const fromBytes = (bytes: Uint8Array) => String.fromCharCode(...bytes);

/** The parts of a Web Serial port that WebSerialTransport uses. */
class SimulatedPort {
  readable: ReadableStream<Uint8Array> | null = null;

  writable: WritableStream<Uint8Array> | null = null;

  private readonly balance: MockTransport;

  constructor(balance: MockTransport) {
    this.balance = balance;
  }

  async open(): Promise<void> {
    // Same as Chrome: a port must be closed before it can be opened again.
    if (this.readable) throw new DOMException('The port is already open.', 'InvalidStateError');
    let controller!: ReadableStreamDefaultController<Uint8Array>;
    this.readable = new ReadableStream({ start: (c) => { controller = c; } });
    this.writable = new WritableStream({
      write: (chunk) => this.balance.write(fromBytes(chunk))
    });
    this.balance.onData = (text) => controller.enqueue(toBytes(text));
    // Unplugged: like Chrome, `readable` goes null and the pending read fails.
    this.balance.onDisconnect = (err) => {
      this.readable = null;
      this.writable = null;
      controller.error(err);
    };
    await this.balance.open();
  }

  async close(): Promise<void> {
    await this.balance.close();
    this.readable = null;
    this.writable = null;
  }
}

/**
 * Replaces navigator.serial with the simulator and exposes the balance as
 * `window.scaleMock` for the DevTools console. Returns the balance.
 */
export const installSimulatedSerial = (balance = new MockTransport()): MockTransport => {
  const port = new SimulatedPort(balance);
  Object.defineProperty(navigator, 'serial', {
    configurable: true,
    value: Object.assign(new EventTarget(), { requestPort: async () => port })
  });
  (globalThis as typeof globalThis & { scaleMock?: MockTransport }).scaleMock = balance;
  return balance;
};
