export default function Avatar({ user, size = 48 }) {
  const style = { width: size, height: size, fontSize: size * 0.4 };
  if (user?.avatarData) {
    return <img className="av" style={style} src={user.avatarData} alt={user.name || ''} />;
  }
  const initial = (user?.name || '?').trim()[0]?.toUpperCase() || '?';
  return <div className="av" style={{ ...style, background: user?.color || '#4db6ac' }}>{initial}</div>;
}
