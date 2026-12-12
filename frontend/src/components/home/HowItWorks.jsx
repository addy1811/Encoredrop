// These numbers match the real system: 200 people admitted at a time, 2 minutes to choose, 5 minutes to pay.
export const STEPS = [
  {
    title: "Join the line",
    text: "Everyone who arrives enters one queue, in the order they came. About 200 people are let in at a time.",
    chip: "Position #42",
  },
  {
    title: "Pick your seat",
    text: "Once you are in, you have two minutes to choose a seat on the map.",
    chip: "1:58 left to choose",
  },
  {
    title: "We hold it for you",
    text: "Your seat is held for five minutes while you pay. Nobody else can take it.",
    chip: "A-12 held for 4:59",
    held: true,
  },
  {
    title: "Pay once",
    text: "One checkout makes one order, even if you click twice. If a payment fails, the seat goes straight back on sale.",
    chip: "You're going!",
    done: true,
  },
];

export const chipClass = ({ held, done }) => `chip${held ? " chip-held" : ""}${done ? " chip-done" : ""}`;

const HowItWorks = () => (
  <section className="home-section" aria-labelledby="how-it-works">
    <h2 id="how-it-works">How a drop works</h2>
    <ol className="steps">
      {STEPS.map((step) => (
        <li key={step.title}>
          <h3>{step.title}</h3>
          <p>{step.text}</p>
          <span className={chipClass(step)}>{step.chip}</span>
        </li>
      ))}
    </ol>
  </section>
);

export default HowItWorks;