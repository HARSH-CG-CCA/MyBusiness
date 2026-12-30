insert into business_records(org,app,site,product,description,amount,status)
select o.id, sample.* from organizations o cross join (values
  ('Subscriptions','Stockholm','Mobile','Business Mobile 50 GB',349,'Active'),
  ('Subscriptions','Gothenburg','Broadband','Office Fiber 1000',1090,'Active'),
  ('Subscriptions','Gothenburg','Mobile','Business Mobile Unlimited',499,'Paused'),
  ('Billing','Stockholm','Mobile','Mobile services',349,'Open'),
  ('Billing','Gothenburg','Broadband','Office connectivity',1090,'Open'),
  ('Billing','Gothenburg','Broadband','Fiber installation',750,'Paid'),
  ('Orders','Stockholm','Mobile','Business Mobile 50 GB',349,'Completed'),
  ('Orders','Gothenburg','Broadband','Office Fiber 1000',1090,'Completed')
) sample(app,site,product,description,amount,status)
where o.id in ('556100-0101','556100-0102')
and not exists (select 1 from business_records b where b.org=o.id);
