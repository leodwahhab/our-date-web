import { Welcome } from "./welcome";

export default function Home() {
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-6 p-8 text-center">
      <div className="flex flex-col gap-2">
        <h1 className="text-4xl font-extrabold">OurDate</h1>
        <p className="text-neutral-400">Our map is on its way.</p>
      </div>
      <Welcome />
    </main>
  );
}
