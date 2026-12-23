export function FaqSection() {
  const items = [
    {
      title: 'Снижает ли быстрый DNS пинг внутри самой игры?',
      body: 'DNS отвечает за перевод имени сервера в IP-адрес до подключения, а также за выбор ближайшего узла CDN для патчей и лаунчеров (Steam, Riot, Epic). На уже установленный маршрут игровых пакетов он влияет редко, но ускоряет вход в матчи, загрузку обновлений и убирает «подвисания» на этапе поиска серверов.',
    },
    {
      title: 'Почему лучше ориентироваться и на джиттер, и на медиану?',
      body: 'Медианный пинг показывает обычную скорость ответа без случайных выбросов, а джиттер — насколько сильно скачет время ответа между запросами. Для игр ровные 28 мс с джиттером 1 мс лучше, чем скачущие 18–75 мс.',
    },
    {
      title: 'Где лучше менять DNS: на ПК или на роутере?',
      body: 'Если играете на консоли или сразу с нескольких устройств, удобнее указать адреса в настройках WAN на роутере — они применятся для всей домашней сети. Для одного компьютера быстрее использовать PowerShell-скрипт в разделе выше.',
    },
  ];

  return (
    <section className="border-t border-slate-200/80 py-10 dark:border-white/[0.08]">
      <h2 className="text-xl font-semibold tracking-tight text-slate-900 dark:text-white">
        Коротко о DNS для игр
      </h2>
      <div className="mt-6 grid grid-cols-1 gap-8 md:grid-cols-3">
        {items.map((item) => (
          <div key={item.title} className="space-y-2">
            <h3 className="text-sm font-semibold leading-snug text-slate-900 dark:text-slate-100">
              {item.title}
            </h3>
            <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-400">
              {item.body}
            </p>
          </div>
        ))}
      </div>
    </section>
  );
}
