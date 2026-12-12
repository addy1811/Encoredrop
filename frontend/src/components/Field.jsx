/** A labelled input: <Field label="Email" type="email" value={...} onChange={...} /> */
const Field = ({ label, className, ...inputProps }) => (
  <label className={className}>
    {label}
    <input {...inputProps} />
  </label>
);

export default Field;