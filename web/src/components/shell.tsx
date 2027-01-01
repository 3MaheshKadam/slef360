import { signIn } from "@/app/actions";
import { Dial } from "@/components/dial";
import { Submit } from "@/components/ui";
import { getAuth } from "@/lib/auth";

export function Loading() {
  return <p className="loading" role="status">Loading</p>;
}

/** A page with one thing to do. */
export function Front({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <main className="front">
      <div>
        <Dial part={0.7} />
        <section>
          <h1>{title}</h1>
          {children}
        </section>
      </div>
    </main>
  );
}

export function SignIn({ challenge = null, phone = null, wasRefused = false }: {
  challenge?: string | null;
  phone?: string | null;
  wasRefused?: boolean;
}) {
  if (!getAuth()) return <Front title="Not set up yet"><p>The database or the Google sign-in is missing.</p></Front>;
  return (
    <Front title={challenge ? "Connect your phone" : "FocusForge"}>
      {wasRefused
        ? <p className="alert" role="alert">That sign-in did not work. Use the Google account this dashboard belongs to.</p>
        : <p>{challenge ? "Sign in first. Then you can agree to connect it." : "See where your time went."}</p>}
      <form action={signIn.bind(null, challenge, phone)}>
        <Submit>Sign in with Google</Submit>
      </form>
    </Front>
  );
}
